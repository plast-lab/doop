package org.clyze.doop.core

import groovy.transform.CompileStatic
import groovy.util.logging.Log4j
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import org.clyze.doop.util.filter.GlobClassFilter
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.commons.ClassRemapper
import org.objectweb.asm.commons.Remapper
import org.objectweb.asm.tree.ClassNode

import static org.apache.commons.io.FileUtils.deleteQuietly

/**
 * The facts cache (--facts-cache DIR): the facts of platform and library jars,
 * generated once and read by every analysis whose program contains them.
 *
 * <p>Only jars whose facts do not depend on the rest of the program are cached.
 * The platform (the JDK) is one unit. A library jar J is cached if every class
 * it references (anywhere in its class files except generic signatures) is
 * defined by J, the platform, other cached library jars, jphantom (a missing
 * class) or nothing at all, if the jphantom classes it needs reference nothing
 * else either, and if its classes are defined nowhere else and none of them is
 * an application class (--regex). The jphantom classes J sees are part of its
 * key, byte for byte: jphantom builds them from every use in the whole program,
 * so a run whose program uses them differently gets another entry. A jar that
 * references an application class is never cached, nor is any jar that
 * depends on it: their facts, and the application's, are generated for each
 * run, with the whole program visible, as without the cache. jphantom's own
 * classes are never cached.
 *
 * <p>An entry is keyed by the jar's content and file name, the keys of the
 * entries it depends on (so, transitively, the platform), the options that
 * change facts and the fact generator itself. Names and versions only make the
 * layout readable (DIR/jdk/PLATFORM/KEY, DIR/ARTIFACT/VERSION/KEY); they never
 * decide reuse. An entry is generated into a temporary directory and renamed
 * into place when complete, under a lock, so concurrent runs never read a
 * partial entry and generate each entry once.
 *
 * <p>The analysis reads every relation from the run's facts directory and from
 * each entry, through links DATABASE/facts-cache/0, 1, ... (see
 * SouffleIODirectives.addFactsCacheInputs). Their number is rounded up to a
 * power of two, the extra links pointing to an entry of empty files, so that
 * runs with similar numbers of entries share one compiled analysis.
 */
@CompileStatic
@Log4j
class FactsCache {

    /** Bumped when the contents or meaning of entries change. */
    static final String LAYOUT_VERSION = "2"
    /** The directory of the database that holds the links to the entries. */
    static final String SLOTS_DIR = "facts-cache"
    static final String MANIFEST = "MANIFEST.txt"
    /** An application regex no class name matches (for generating entries). */
    static final String NO_APP_REGEX = "-no-application-classes-"
    static final String EMPTY_INPUT_CLASS = "org.clyze.doop.factscache.Input"

    /**
     * Options that only change the per-run facts (the application's or those
     * Doop writes itself) or the logic, never those of the cached jars: left
     * out of the entry keys. Every other option that changes facts
     * (forCacheID) is in the keys.
     */
    static final Set<String> PER_RUN_OPTIONS = [
        'TAMIFLEX', 'KEEP_SPEC', 'SPECIAL_CONTEXT_SENSITIVITY_METHODS', 'USER_DEFINED_PARTITIONS',
        'X_IMPORT_PARTITIONS', 'X_ZIPPER', 'APP_REGEX', 'AUTO_APP_REGEX_MODE',
        'INFORMATION_FLOW_EXTRA_CONTROLS', 'TAINT_SPEC', 'HEAPDL_NOSTRINGS', 'HEAPDL_DYNAMICVARPOINTSTO',
        'UNIQUE_FACTS', 'NATIVE_CODE_BACKEND', 'ONLY_PRECISE_NATIVE_STRINGS',
        'THOROUGH_FACT_GEN', 'ALSO_RESOLVE', 'MAIN_CLASS', 'ENTRY_POINTS', 'HEAPDLS', 'X_EXTRA_FACTS'] as Set<String>

    final File root

    FactsCache(File root) {
        this.root = root.canonicalFile
        this.root.mkdirs()
    }

    /** A cached unit: the platform jars, or one library jar. */
    static class Entry {
        String kind              // "platform" or "library"
        List<File> jars          // the jars whose facts it holds
        String key
        File dir
        List<File> classpath     // what else must be visible to generate it
        List<String> description = []
        File phantomsJar         // the run's jphantom jar, if the entry needs classes of it
        SortedSet<String> phantomClasses = new TreeSet<>()   // those classes
    }

    /** What a run takes from the cache. */
    static class Plan {
        List<Entry> entries = []
        /** The archives whose facts come from the cache (as given to the fact generator). */
        Set<File> cachedJars = new LinkedHashSet<>()
        /** Library jars generated per run, with the reason. */
        Map<File, String> perRun = new LinkedHashMap<>()
        int slots
    }

    // ---------------------------------------------------------------- scanning

    /** The classes a jar defines and the classes its class files reference. */
    static class JarScan {
        String sha256
        Set<String> defined = new TreeSet<>()
        Set<String> referenced = new TreeSet<>()
    }

    static String sha256(File f) {
        MessageDigest md = MessageDigest.getInstance("SHA-256")
        f.withInputStream { InputStream in0 ->
            byte[] buf = new byte[1 << 16]
            int n
            while ((n = in0.read(buf)) > 0)
                md.update(buf, 0, n)
        }
        return md.digest().encodeHex().toString()
    }

    static String sha256(String s) {
        return MessageDigest.getInstance("SHA-256").digest(s.getBytes("UTF-8")).encodeHex().toString()
    }

    /**
     * Records every class name a class file uses, except in generic signatures.
     * The remapper visits into a ClassNode: with a visitor that returns no
     * method, field or annotation visitors, ClassRemapper would skip method
     * bodies (instructions, constants, handlers) and annotation values.
     */
    private static class RefRecorder extends Remapper {
        final Set<String> names
        RefRecorder(Set<String> names) { this.names = names }
        @Override
        String map(String internalName) {
            names.add(internalName.replace('/' as char, '.' as char))
            return internalName
        }
        @Override
        String mapSignature(String signature, boolean typeSignature) {
            // Generic signatures become strings in the facts; no class is resolved for them.
            return signature
        }
    }

    /** Scans a jar, or reads the scan of the same contents from the cache. */
    JarScan scan(File jar) {
        String sha = sha256(jar)
        File saved = new File(new File(root, ".scan"), "${sha}-${LAYOUT_VERSION}.txt")
        JarScan s = new JarScan(sha256: sha)
        if (saved.isFile()) {
            saved.eachLine('UTF-8') { String line ->
                if (line.startsWith('D '))
                    s.defined << line.substring(2)
                else if (line.startsWith('R '))
                    s.referenced << line.substring(2)
            }
            return s
        }
        new ZipFile(jar).withCloseable { ZipFile z ->
            for (ZipEntry e : Collections.list(z.entries())) {
                String n = e.name
                if (e.directory || !n.endsWith('.class') || n.startsWith('META-INF/versions/') || n.endsWith('module-info.class'))
                    continue
                z.getInputStream(e).withCloseable { InputStream in0 ->
                    ClassReader cr = new ClassReader(in0)
                    s.defined << cr.className.replace('/' as char, '.' as char)
                    cr.accept(new ClassRemapper(new ClassNode(), new RefRecorder(s.referenced)), 0)
                }
            }
        }
        // Array descriptors may be recorded as names: keep class names only.
        s.referenced.removeIf { String r -> r.startsWith('[') }
        saved.parentFile.mkdirs()
        File tmp = new File(saved.parentFile, saved.name + ".tmp-" + UUID.randomUUID())
        tmp.withWriter('UTF-8') { Writer w ->
            s.defined.each { w.write('D ' + it + '\n') }
            s.referenced.each { w.write('R ' + it + '\n') }
        }
        Files.move(tmp.toPath(), saved.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        return s
    }

    /**
     * The classes of jphantom's jar: for each, the hash of its bytes and the
     * classes it references (except in generic signatures).
     */
    static void scanClasses(File jar, Map<String, String> shas, Map<String, Set<String>> refs) {
        new ZipFile(jar).withCloseable { ZipFile z ->
            for (ZipEntry e : Collections.list(z.entries())) {
                if (e.directory || !e.name.endsWith('.class'))
                    continue
                byte[] bytes = z.getInputStream(e).withCloseable { InputStream in0 -> in0.bytes }
                ClassReader cr = new ClassReader(bytes)
                String name = cr.className.replace('/' as char, '.' as char)
                Set<String> r = new TreeSet<>()
                cr.accept(new ClassRemapper(new ClassNode(), new RefRecorder(r)), 0)
                r.removeIf { String x -> x.startsWith('[') }
                MessageDigest md = MessageDigest.getInstance("SHA-256")
                shas[name] = md.digest(bytes).encodeHex().toString()
                refs[name] = r
            }
        }
    }

    // ---------------------------------------------------------------- planning

    /**
     * Decides which jars of a run come from the cache.
     *
     * @param apps        the application inputs
     * @param libs        the library jars (dependencies), without jphantom's
     * @param phantoms    the jar of jphantom's generated classes, or null
     * @param platform    the platform jars
     * @param appRegex    the application regex (--regex)
     * @param optionsKey  the key of the fact-affecting options and the fact generator
     * @param platformName e.g. java_17
     */
    Plan plan(List<File> apps, List<File> libs, File phantoms, List<File> platform,
              String appRegex, String optionsKey, String platformName) {
        Plan plan = new Plan()
        List<File> all = (apps + libs + (phantoms ? [phantoms] : []) + platform) as List<File>
        for (File f : all)
            if (!f.isFile() || !(f.name.toLowerCase().endsWith('.jar') || f.name.toLowerCase().endsWith('.zip'))) {
                log.warn "WARNING: facts cache not used: ${f} is not a jar file"
                libs.each { plan.perRun[it] = "the program has an input that is not a jar" }
                return plan
            }

        Map<File, JarScan> scans = new LinkedHashMap<>()
        long t0 = System.currentTimeMillis()
        for (File f : all)
            scans[f] = scan(f)
        log.info "Facts cache: scanned ${all.size()} jars in ${(System.currentTimeMillis() - t0) / 1000.0} s"

        // Which jars define each class.
        Map<String, List<File>> owners = new HashMap<>()
        scans.each { File f, JarScan s -> s.defined.each { String c -> owners.computeIfAbsent(c) { [] as List<File> } << f } }
        Set<File> platformSet = new HashSet<>(platform)
        Map<String, Integer> fileNames = new HashMap<>()
        all.each { File f -> fileNames.merge(f.name, 1, Integer.&sum) }

        // The platform: its classes are defined nowhere else, and the classes it
        // references but lacks are defined by no other jar (not even jphantom's).
        Set<String> pDefined = new HashSet<>(), pRefs = new HashSet<>()
        platform.each { File f -> pDefined.addAll(scans[f].defined); pRefs.addAll(scans[f].referenced) }
        String pProblem = null
        for (String c : pDefined)
            if (owners[c].any { File o -> !platformSet.contains(o) }) { pProblem = "class ${c} is also defined in ${owners[c].find { !platformSet.contains(it) }.name}"; break }
        if (!pProblem)
            for (String r : pRefs)
                if (!pDefined.contains(r) && owners[r]) { pProblem = "the platform references ${r}, which ${owners[r][0].name} defines"; break }
        if (!pProblem)
            for (File f : platform)
                if (fileNames[f.name] > 1) { pProblem = "another jar is also named ${f.name}"; break }
        if (pProblem) {
            log.warn "WARNING: facts cache not used: ${pProblem}"
            libs.each { plan.perRun[it] = "the platform is not cached" }
            return plan
        }
        String pKey = sha256(["platform", LAYOUT_VERSION, optionsKey, platformName,
                              platform.collect { File f -> f.name + ':' + scans[f].sha256 }.join(',')].join('\n'))
        Entry pEntry = new Entry(kind: 'platform', jars: platform, key: pKey, classpath: [],
                                 dir: new File(new File(new File(root, 'jdk'), safe(platformName)), pKey))
        platform.each { File f -> pEntry.description << "${f.name} sha256=${scans[f].sha256}".toString() }

        // jphantom's classes (generated from the whole program, never cached).
        Map<String, String> phSha = new HashMap<>()
        Map<String, Set<String>> phRefs = new HashMap<>()
        if (phantoms)
            scanClasses(phantoms, phSha, phRefs)

        // Library jars: direct dependencies on other libraries, the jphantom
        // classes they see, or a reason not to cache.
        GlobClassFilter appFilter = appRegex ? new GlobClassFilter(appRegex) : null
        Map<File, Set<File>> deps = new LinkedHashMap<>()
        Map<File, SortedSet<String>> phOf = new LinkedHashMap<>()
        Map<File, String> phSig = new HashMap<>()
        Map<File, String> reason = new LinkedHashMap<>()
        for (File j : libs) {
            JarScan s = scans[j]
            Set<File> d = new LinkedHashSet<>()
            SortedSet<String> ph = new TreeSet<>(), absent = new TreeSet<>()
            Deque<String> phTodo = new ArrayDeque<>()
            String why = null
            if (fileNames[j.name] > 1)
                why = "another jar is also named ${j.name}"
            if (!why)
                for (String c : s.defined) {
                    if (owners[c].size() > 1) { why = "class ${c} is also defined in ${owners[c].find { it != j }.name}"; break }
                    if (appFilter != null && appFilter.matches(c)) { why = "class ${c} is an application class (--regex)"; break }
                }
            if (!why)
                for (String r : s.referenced) {
                    if (s.defined.contains(r) || pDefined.contains(r))
                        continue
                    List<File> o = owners[r]
                    if (!o) { absent << r; continue }      // Soot makes a phantom class, as in a full run
                    File k = o[0]
                    if (k == phantoms) { if (ph.add(r)) phTodo << r; continue }
                    if (!libs.contains(k)) { why = "it references application class ${r}"; break }
                    d << k
                }
            // The jphantom classes J sees, and what they reference in turn.
            while (!why && !phTodo.isEmpty()) {
                String c = phTodo.poll()
                for (String r : phRefs[c]) {
                    if (r == c || pDefined.contains(r) || s.defined.contains(r))
                        continue
                    List<File> o = owners[r]
                    if (!o) { absent << r; continue }
                    File k = o[0]
                    if (k == phantoms) { if (ph.add(r)) phTodo << r; continue }
                    if (!libs.contains(k)) { why = "it references ${c} (jphantom), which references application class ${r}"; break }
                    d << k
                }
            }
            if (why)
                reason[j] = why.toString()
            deps[j] = d
            phOf[j] = ph
            phSig[j] = (ph.collect { String c -> "${c}:${phSha[c]}".toString() } + ["absent:" + absent.join(',')]).join(',')
        }
        // A jar that depends on a jar generated per run is generated per run too.
        boolean changed = true
        while (changed) {
            changed = false
            for (File j : libs)
                if (!reason.containsKey(j)) {
                    File bad = deps[j].find { reason.containsKey(it) }
                    if (bad) { reason[j] = "it depends on ${bad.name}, which is not cached".toString(); changed = true }
                }
        }
        plan.perRun.putAll(reason)

        // Keys: the strongly connected components of the dependencies (jars that
        // reference each other) are keyed together.
        List<File> cacheable = libs.findAll { !reason.containsKey(it) }
        Map<File, Integer> comp = sccs(cacheable, deps)
        Map<Integer, String> compKey = new HashMap<>()
        Closure<String> keyOf
        keyOf = { Integer ci ->
            String k = compKey[ci]
            if (k != null)
                return k
            List<File> members = cacheable.findAll { comp[it] == ci }
            SortedSet<String> depKeys = new TreeSet<>()
            members.each { File m -> deps[m].each { File o -> if (comp[o] != ci) depKeys << (keyOf(comp[o]) as String) } }
            k = sha256(["libraries", LAYOUT_VERSION, pKey,
                        members.collect { File f -> f.name + ':' + scans[f].sha256 + ':' + sha256(phSig[f]) }.sort().join(','),
                        depKeys.join(',')].join('\n'))
            compKey[ci] = k
            return k
        }
        plan.entries << pEntry
        plan.cachedJars.addAll(platform)
        for (File j : cacheable) {
            String key = sha256(["library", keyOf(comp[j]), j.name, scans[j].sha256, phSig[j]].join('\n'))
            // Everything the jar's code may reach: its component and dependencies, transitively.
            Set<File> closure = new LinkedHashSet<>()
            Deque<File> todo = new ArrayDeque<>(deps[j])
            while (!todo.isEmpty()) {
                File o = todo.poll()
                if (o != j && closure.add(o))
                    todo.addAll(deps[o])
            }
            List<String> coords = coordinates(j)
            Entry e = new Entry(kind: 'library', jars: [j], key: key, classpath: closure as List<File>,
                                dir: new File(new File(new File(root, safe(coords[0])), safe(coords[1])), key))
            e.description << "${j.name} sha256=${scans[j].sha256}".toString()
            closure.each { File o -> e.description << "depends on ${o.name} sha256=${scans[o].sha256}".toString() }
            // jphantom classes visible when generating it: its own and those of its dependencies.
            ([j] + (closure as List<File>)).each { File o -> e.phantomClasses.addAll(phOf[o]) }
            if (e.phantomClasses) {
                e.phantomsJar = phantoms
                e.phantomClasses.each { String c -> e.description << "sees jphantom class ${c} sha256=${phSha[c]}".toString() }
            }
            plan.entries << e
            plan.cachedJars << j
        }
        int n = plan.entries.size()
        int slots = 4
        while (slots < n)
            slots *= 2
        plan.slots = slots
        return plan
    }

    /** Tarjan's strongly connected components, numbered. */
    private static Map<File, Integer> sccs(List<File> nodes, Map<File, Set<File>> deps) {
        Map<File, Integer> index = new HashMap<>(), low = new HashMap<>(), comp = new HashMap<>()
        Deque<File> stack = new ArrayDeque<>()
        Set<File> onStack = new HashSet<>()
        int[] counter = [0, 0] as int[]
        Set<File> nodeSet = new HashSet<>(nodes)
        Closure visit
        visit = { File v ->
            index[v] = counter[0]; low[v] = counter[0]; counter[0]++
            stack.push(v); onStack << v
            for (File w : deps[v]) {
                if (!nodeSet.contains(w)) continue
                if (!index.containsKey(w)) {
                    visit(w)
                    low[v] = Math.min(low[v], low[w])
                } else if (onStack.contains(w))
                    low[v] = Math.min(low[v], index[w])
            }
            if (low[v] == index[v]) {
                File w
                int c = counter[1]++
                while (true) {
                    w = stack.pop(); onStack.remove(w); comp[w] = c
                    if (w == v) break
                }
            }
        }
        nodes.each { File v -> if (!index.containsKey(v)) visit(v) }
        return comp
    }

    /** [artifactId, version] of a jar: from its Maven metadata, else its file name. */
    static List<String> coordinates(File jar) {
        try {
            new ZipFile(jar).withCloseable { ZipFile z ->
                List<ZipEntry> poms = Collections.list(z.entries()).findAll { ZipEntry e ->
                    e.name.startsWith('META-INF/maven/') && e.name.endsWith('/pom.properties') } as List<ZipEntry>
                if (poms.size() == 1) {
                    Properties p = new Properties()
                    z.getInputStream(poms[0]).withCloseable { p.load(it) }
                    if (p.getProperty('artifactId') && p.getProperty('version'))
                        return [p.getProperty('artifactId'), p.getProperty('version')]
                }
                return null
            }
        } catch (Exception ignored) { }
        String base = jar.name.replaceAll(/\.(jar|zip)$/, '')
        def m = base =~ /^(.+?)-(\d[^-]*(?:-.*)?)$/
        return m.matches() ? [m.group(1), m.group(2)] : [base, '-']
    }

    private static String safe(String s) {
        String r = s.replaceAll(/[^A-Za-z0-9._+-]/, '_')
        return r.startsWith('.') ? '_' + r : r
    }

    // ---------------------------------------------------------------- entries

    /**
     * Makes sure an entry exists: if it does not, generates it with the given
     * closure (called with a fresh directory) and moves it into place. Other
     * processes wanting the same entry wait on its lock and then reuse it.
     *
     * @return true if this call generated the entry
     */
    boolean ensure(Entry e, String manifestExtra, Closure<Void> generate) {
        if (e.dir.isDirectory())
            return false
        e.dir.parentFile.mkdirs()
        File lockFile = new File(e.dir.parentFile, e.key + ".lock")
        FileChannel ch = FileChannel.open(lockFile.toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
        FileLock lock = null
        File tmp = new File(e.dir.parentFile, e.key + ".tmp-" + UUID.randomUUID())
        try {
            lock = ch.lock()
            if (e.dir.isDirectory())
                return false
            tmp.mkdirs()
            generate(tmp)
            new File(tmp, MANIFEST).withWriter('UTF-8') { Writer w ->
                w.write("# Doop facts cache entry (layout ${LAYOUT_VERSION}), created ${new Date()}\n")
                w.write("kind: ${e.kind}\nkey: ${e.key}\n")
                e.description.each { w.write(it + '\n') }
                w.write(manifestExtra)
            }
            Files.move(tmp.toPath(), e.dir.toPath(), StandardCopyOption.ATOMIC_MOVE)
            return true
        } finally {
            deleteQuietly(tmp)
            lock?.release()
            ch.close()
        }
    }

    /**
     * The entry of empty facts files, which fills the slots no entry uses;
     * its files are also the relations the analysis reads from every slot.
     */
    File emptyEntry(String format, String codec, String optionsKey) {
        // Keyed like the entries: another fact generator may write other relations.
        File dir = new File(new File(root, 'empty'), safe(format + (codec ? '-' + codec : '')) + '-' + sha256([LAYOUT_VERSION, optionsKey].join('\n')))
        Entry e = new Entry(kind: 'empty', jars: [], key: dir.name, dir: dir)
        ensure(e, "") { File tmp ->
            new org.clyze.doop.common.Database(tmp.canonicalPath, true, format, codec, 1).close()
            return null
        }
        return dir
    }

    /**
     * The input of the fact generator for the platform's entry: a jar with one
     * empty class (its facts are not generated, see --skip-facts-of).
     */
    File emptyJar() {
        File jar = new File(root, "empty-input-${LAYOUT_VERSION}.jar")
        if (!jar.isFile()) {
            File tmp = new File(root, jar.name + ".tmp-" + UUID.randomUUID())
            org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0)
            cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, EMPTY_INPUT_CLASS.replace('.' as char, '/' as char), null, 'java/lang/Object', null)
            cw.visitEnd()
            new java.util.jar.JarOutputStream(new FileOutputStream(tmp), new java.util.jar.Manifest()).withCloseable { java.util.jar.JarOutputStream out ->
                out.putNextEntry(new java.util.jar.JarEntry(EMPTY_INPUT_CLASS.replace('.' as char, '/' as char) + '.class'))
                out.write(cw.toByteArray())
                out.closeEntry()
            }
            Files.move(tmp.toPath(), jar.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        }
        return jar
    }

    /**
     * A jar of the given classes of jphantom's jar, to generate an entry with
     * exactly the jphantom classes its key names.
     */
    static void phantomSubset(File phantoms, Set<String> classes, File out) {
        Set<String> wanted = classes.collect { String c -> c.replace('.' as char, '/' as char) + '.class' } as Set<String>
        int n = 0
        new ZipFile(phantoms).withCloseable { ZipFile z ->
            new java.util.jar.JarOutputStream(new FileOutputStream(out)).withCloseable { java.util.jar.JarOutputStream jout ->
                for (ZipEntry e : Collections.list(z.entries()).sort { ZipEntry x -> x.name })
                    if (wanted.contains(e.name)) {
                        jout.putNextEntry(new java.util.jar.JarEntry(e.name))
                        jout.write(z.getInputStream(e).withCloseable { InputStream in0 -> in0.bytes })
                        jout.closeEntry()
                        n++
                    }
            }
        }
        if (n != wanted.size())
            throw new RuntimeException("facts cache: ${wanted.size() - n} jphantom class(es) missing from ${phantoms}")
    }

    /** The relations' file names (R.facts) of an entry, from its .facts or .parquet files. */
    static Set<String> relationFiles(File dir) {
        Set<String> names = new TreeSet<>()
        dir.eachFile { File f ->
            if (f.name.endsWith('.facts'))
                names << f.name
            else if (f.name.endsWith('.parquet'))
                names << f.name.substring(0, f.name.length() - '.parquet'.length()) + '.facts'
        }
        return names
    }

    /**
     * Links DATABASE/facts-cache/0 ... to the plan's entries, the remaining
     * slots to the empty entry.
     */
    static List<File> linkSlots(File database, Plan plan, File empty) {
        File slotsDir = new File(database, SLOTS_DIR)
        deleteQuietly(slotsDir)
        slotsDir.mkdirs()
        List<File> used = []
        for (int i = 0; i < plan.slots; i++) {
            File target = i < plan.entries.size() ? plan.entries[i].dir : empty
            Files.createSymbolicLink(new File(slotsDir, i as String).toPath(), target.toPath())
            if (i < plan.entries.size())
                used << target
        }
        return used
    }
}
