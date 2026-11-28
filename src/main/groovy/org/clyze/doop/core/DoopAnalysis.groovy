package org.clyze.doop.core

import groovy.util.logging.Log4j
import heapdl.core.MemoryAnalyser
import org.apache.commons.io.FilenameUtils
import org.apache.log4j.Logger
import org.clyze.analysis.Analysis
import org.clyze.analysis.AnalysisOption
import org.clyze.doop.common.CHA
import org.clyze.doop.common.DoopErrorCodeException
import org.clyze.doop.util.ClassPathHelper
import org.clyze.doop.util.Resource
import org.clyze.doop.utils.CPreprocessor
import org.clyze.input.InputResolutionContext
import org.clyze.utils.*
import org.codehaus.groovy.runtime.StackTraceUtils

import java.lang.reflect.Field
import java.lang.reflect.InvocationTargetException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

import static org.apache.commons.io.FileUtils.*

/**
 * A DOOP analysis that holds all the relevant options (vars, paths, etc) and implements all the relevant steps.
 */
@Log4j
abstract class DoopAnalysis extends Analysis implements Runnable {

    /**
     * The facts dir for the input facts
     */
    protected File factsDir

    /**
     * The underlying workspace
     */
    protected File database

    /**
     * The analysis input resolution mechanism
     */
    InputResolutionContext ctx

    /**
     * Used for invoking external commands
     */
    protected Executor executor

    /**
     * Used for invoking the C preprocessor
     */
    protected CPreprocessor cpp

    /**
     * Total time for the fact generator invocation
     */
    protected long factGenTime

    /**
     * The suffix of information flow platforms.
     */
    static final String INFORMATION_FLOW_SUFFIX = "-sources-and-sinks"

    @Override
    String getId() { options.USER_SUPPLIED_ID.value as String }

    String getName() { options.ANALYSIS.value.toString().replace(File.separator, "-") }

    File getOutDir() { options.OUT_DIR.value as File }

    File getCacheDir() { options.CACHE_DIR.value as File }

    List<File> getInputFiles() { options.INPUTS.value as List<File> }

    List<File> getLibraryFiles() { options.LIBRARIES.value as List<File> }

    File getDatabase() { database }

    FactGenerator0 gen0

    /*
     * Use a java-way to construct the instance (instead of using Groovy's automatically generated Map constructor)
     * in order to ensure that internal state is initialized at one point and the init method is no longer required.
     */

    protected DoopAnalysis(Map<String, AnalysisOption<?>> options,
                           InputResolutionContext ctx,
                           Map<String, String> commandsEnvironment) {
        super(new DoopAnalysisFamily(), options)
        this.ctx = ctx

        if (!options.INPUT_ID.value) {
            log.info "New $name analysis"
            log.info "Id       : $id"
            log.info "Inputs   : ${inputFiles.join(', ')}"
            log.info "Libraries: ${libraryFiles.join(', ')}"
        } else
            log.info "New $name analysis on user-provided facts at ${options.INPUT_ID.value} - id: $id"

        database = new File(outDir, "database")
        database.mkdirs()

        factsDir = database
        gen0 = new FactGenerator0(factsDir)

        executor = new Executor(outDir, commandsEnvironment)
        cpp = new CPreprocessor(this, executor)

        new File(outDir, "meta").withWriter { it.write(this.toString()) }
    }

    String toString() {
        return options.values().collect { AnalysisOption option ->
            def v = option.value
            return "${option.id}=${v instanceof List ? (v as List).join(" ") : v as String}"
        }.sort().join("\n") + "\n"
    }

    @Override
    abstract void run()

    /**
     * Copies (or makes a symbolic link of) facts from an existing
     * directory to the "facts" directory of an analysis. Used both
     * when reading cached facts and when starting an analysis from
     * existing facts.
     *
     * @param fromDir the existing directory containing the facts
     */
    protected void linkOrCopyFacts(File fromDir) {
        if (options.X_SYMLINK_INPUT_FACTS.value) {
            try {
                fromDir.eachFile { file ->
                    Files.createSymbolicLink(new File(factsDir, file.name).toPath(), file.toPath())
                }
                return
            } catch (UnsupportedOperationException ignored) {
                log.warn("WARNING: Filesystem does not support symbolic links, copying directory instead...")
            }
        }

        if (fromDir != database)
            deleteQuietly(factsDir)
        factsDir.mkdirs()
        log.debug "Copying: ${fromDir} -> ${factsDir}"
        FileOps.copyDirContents(fromDir, factsDir)
    }

    /**
     * Generates the facts that do not need a call to the front end. Such
     * facts can also be written on top of reused facts.
     */
    protected void generateFacts0() {

        gen0.touch()

        if (options.KEEP_SPEC.value)
            gen0.writeKeepSpec(options.KEEP_SPEC.value as String)

        if (options.TAINT_SPEC.value)
            gen0.writeTaintSpec(options.TAINT_SPEC.value as String)

        if (!options.PYTHON.value && options.MAIN_CLASS.value)
            gen0.writeMainClassFacts(options.MAIN_CLASS.value)

        if (options.INFORMATION_FLOW_EXTRA_CONTROLS.value)
            gen0.writeExtraSensitiveControls(options.INFORMATION_FLOW_EXTRA_CONTROLS.value.toString())

        if (options.DACAPO.value) {
            def benchmark = FilenameUtils.getBaseName(inputFiles[0].toString())
            def benchmarkCap = (benchmark as String).toLowerCase().capitalize()
            gen0.writeDacapoFacts(benchmark, benchmarkCap)
        } else if (options.DACAPO_BACH.value) {
            def benchmark = FilenameUtils.getBaseName(inputFiles[0].toString())
            def benchmarkCap = (benchmark as String).toLowerCase().capitalize()
            gen0.writeDacapoBachFacts(benchmarkCap)
        }

        if (options.TAMIFLEX.value) {
            File origTamFile = new File(options.TAMIFLEX.value.toString())
            gen0.writeTamiflexFacts(origTamFile)
        }

        if (options.ENTRY_POINTS.value)
            writeEntryPoints(options.ENTRY_POINTS.value as Collection<String>)

        if (options.X_EXTRA_FACTS.value) {
            for (String extraFactsPath : options.X_EXTRA_FACTS.value as Collection<String>) {
                File extraFacts = new File(extraFactsPath)
                if (extraFacts.exists()) {
                    log.info "Augmenting ${extraFacts.name} with file: ${extraFactsPath}"
                    File target = new File(database, extraFacts.name)
                    extraFacts.withReader("UTF-8") { extraIn ->
                        target.withWriterAppend("UTF-8") { targetOut ->
                            targetOut << extraIn
                        }
                    }
                } else
                    log.warn "WARNING: Facts file does not exist: ${extraFactsPath}"
            }

        }
    }

    /**
     * Adds the methods listed in the --entry-points files to EntryPointMethod.
     * A missing file or a line that is not a method signature fails the analysis:
     * a silently dropped entry point would make the results incomplete.
     */
    private void writeEntryPoints(Collection<String> paths) {
        List<String> methods = []
        for (String path : paths) {
            File f = new File(path)
            if (!f.isFile())
                throw new RuntimeException("ERROR: entry points file does not exist: ${path}")
            f.eachLine("UTF-8") { String line, int lineNo ->
                String sig = line.trim()
                if (sig.isEmpty() || sig.startsWith('#'))
                    return
                if (!(sig ==~ /<[^:<>]+: [^ ]+ [^ (]+\(.*\)>/))
                    throw new RuntimeException("ERROR: ${path}:${lineNo}: not a method signature: ${sig}")
                methods << sig
            }
        }
        log.info "Entry points: ${methods.size()} method(s) from ${paths.join(', ')}"
        new File(database, 'EntryPointMethod.facts').withWriterAppend('UTF-8') { w ->
            methods.each { w.write(it + '\n') }
        }
    }

    /**
     * Initializes the facts directory. This method may be called repeatedly,
     * when restarting fact generation.
     */
    protected void initFactsDir() {
        deleteQuietly(factsDir)
        factsDir.mkdirs()
        generateFacts0()
    }

    /**
     * Completes reused (cached or user-provided) facts with what belongs to the
     * run rather than to the program: the front-end-free facts files must exist
     * (empty when the reused facts predate them, e.g. TaintSpecEntry.facts), and
     * the taint specification is written afresh, since it is an input of this
     * run and the reused directory may be hard-linked.
     */
    protected void completeReusedFacts() {
        gen0.touch()
        if (options.TAINT_SPEC.value)
            gen0.writeTaintSpec(options.TAINT_SPEC.value as String)
    }

    protected void generateFacts() throws DoopErrorCodeException {

        if (options.CACHE.value) {
            log.info "Using cached facts from $cacheDir"
            linkOrCopyFacts(cacheDir)
            completeReusedFacts()
        } else if (options.INPUT_ID.value) {
            def importedFactsDir = options.INPUT_ID.value as File
            log.info "Using user-provided facts from ${importedFactsDir} in ${factsDir}"
            linkOrCopyFacts(importedFactsDir)
            completeReusedFacts()
        } else {

            log.info "-- Fact Generation --"
            initFactsDir()

            // Multi-release jars are replaced by what the analyzed platform's
            // JVM loads from them, before anything reads them.
            flattenMultiReleaseJars()

            // Missing classes are always generated by jphantom: the facts then
            // describe one fixed environment, instead of Soot's phantoms, which
            // depend on the order bodies are retrieved in (not deterministic).
            runJPhantom()

            Set<String> tmpDirs = [] as Set
            try {
                if (options.PYTHON.value) {
                    runPython(tmpDirs)
                } else if (options.WALA_FACT_GEN.value) {
                    runFrontEnd(tmpDirs, FrontEnd.WALA, null)
                } else if (options.X_DEX_FACT_GEN.value) {
                    runFrontEnd(tmpDirs, FrontEnd.DEX, new CHA())
                    // // Step 1. Run Soot in platform-only mode for fact
                    // // generation, to fill in non .dex facts and the type
                    // // hierarchy. Pur results in <factsDir>.
                    // options.X_FACTS_SUBSET.value = "PLATFORM"
                    // runFrontEnd(tmpDirs, FrontEnd.SOOT, null)
                    // // Step 2. Read CHA information from Soot run.
                    // CHA cha = new CHA()
                    // gen0.fillCHAFromSootFacts(cha)
                    // // Step 3. Run Dex front end with CHA information.
                    // File origFactsDir = factsDir
                    // File nonSSAFactsDir = new File("${factsDir}/nonSSA")
                    // log.info "Creating non-SSA facts directory ${nonSSAFactsDir}"
                    // nonSSAFactsDir.mkdirs()
                    // factsDir = nonSSAFactsDir
                    // options.X_FACTS_SUBSET.value = null
                    // runFrontEnd(tmpDirs, FrontEnd.DEX, cha)
                    // factsDir = origFactsDir
                    // // Step 4. Run SSA transformation in nonSSAFactsDir,
                    // // output in ssaFactsDir.
                    // // ...
                    // // Step 5. Merge factsDir + ssaFactsDir. This can also be
                    // // done in Datalog, either as merged output in step 4 or
                    // // with extra support in import-facts.dl.
                    // // ...
                } else {
                    runFrontEnd(tmpDirs, FrontEnd.SOOT, null)
                }
            } catch (all) {
                all = StackTraceUtils.deepSanitize all
                log.info all
                throw DoopErrorCodeException.error8(all)
            } finally {
                JHelper.cleanUp(tmpDirs)
            }

            if (options.UNIQUE_FACTS.value) {
                def timing = Helper.timing {
                    factsDir.eachFileMatch(~/.*.facts/) { file ->
                        def uniqueLines = file.readLines() as SortedSet<String>
                        uniqueLines.sort()
                        def tmp = new File(factsDir, "${file.name}.tmp")
                        tmp.withWriter { w -> uniqueLines.each { w.writeLine(it) } }
                        tmp.renameTo(file)
                    }
                }
                log.info "Time to make facts unique: $timing"
            }

            if (!options.INPUT_ID.value && !options.CACHE.value) {
                if (options.HEAPDLS.value) {
                    runHeapDL(options.HEAPDLS.value.collect { File f -> f.canonicalPath })
                }

                if (options.DONT_CACHE_FACTS.value)
                    log.info "Facts will not be cached."
                else {
                    log.info "Caching facts in $cacheDir"
                    // Copy next to the entry and rename it into place when complete: a
                    // failed copy (e.g. a full disk) must not leave an entry that later
                    // runs reuse as if it held all the facts.
                    File partial = new File(cacheDir.parentFile, cacheDir.name + ".partial")
                    deleteQuietly(partial)
                    try {
                        partial.mkdirs()
                        copyDirectory(factsDir, partial)
                        new File(partial, "meta").withWriter { BufferedWriter w -> w.write(cacheMeta()) }
                        deleteQuietly(cacheDir)
                        Files.move(partial.toPath(), cacheDir.toPath(), StandardCopyOption.ATOMIC_MOVE)
                    } catch (IOException ex) {
                        deleteQuietly(partial)
                        log.error "ERROR: could not cache the facts in ${cacheDir}: ${ex}"
                        throw ex
                    }
                }
            } else {
                log.warn "WARNING: Imported facts are not cached."
            }
            log.info "----"
        }

        if (options.SPECIAL_CONTEXT_SENSITIVITY_METHODS.value) {
            File origSpecialCSMethodsFile = new File(options.SPECIAL_CONTEXT_SENSITIVITY_METHODS.value.toString())
            File destSpecialCSMethodsFile = new File(factsDir, "SpecialContextSensitivityMethod.facts")
            Files.copy(origSpecialCSMethodsFile.toPath(), destSpecialCSMethodsFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }

        if (options.X_ZIPPER.value) {
            File origZipperFile = new File(options.X_ZIPPER.value.toString())
            File destZipperFile = new File(factsDir, "ZipperPrecisionCriticalMethod.facts")
            Files.copy(origZipperFile.toPath(), destZipperFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }

        if (options.USER_DEFINED_PARTITIONS.value) {
            File origPartitionsFile = new File(options.USER_DEFINED_PARTITIONS.value.toString())
            File destPartitionsFile = new File(factsDir, "TypeToPartition.facts")
            Files.copy(origPartitionsFile.toPath(), destPartitionsFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }

        writeNameRanks()
    }

    /**
     * Writes TypeRank.facts and HeapRank.facts: every type and every heap
     * allocation of the facts, numbered in the order of their names. The
     * logic uses these ranks wherever it must pick one element of a set (a
     * representative class or heap), so that the choice depends on the
     * program alone, not on the order in which an engine interns strings
     * (which is what ord() returns, and which varies across engines and
     * across fact generations).
     */
    protected void writeNameRanks() {
        def ranks = [
            "TypeRank": ["ClassType", "InterfaceType", "ArrayType"],
            "HeapRank": ["NormalHeap", "StringConstant", "ClassHeap", "MethodHandleConstant", "MethodTypeConstant"],
        ]
        def timing = Helper.timing {
            ranks.each { String rank, List<String> sources ->
                SortedSet<String> names = new TreeSet<>()
                sources.each { String src ->
                    File f = new File(factsDir, "${src}.facts")
                    if (f.exists())
                        f.eachLine { String line ->
                            int tab = line.indexOf('\t')
                            names << (tab < 0 ? line : line.substring(0, tab))
                        }
                }
                File out = new File(factsDir, "${rank}.facts")
                Files.deleteIfExists(out.toPath())   // may be a symbolic link into the facts cache
                out.withWriter { BufferedWriter w ->
                    int i = 0
                    names.each { String n -> w.write(n); w.write('\t'); w.write(Integer.toString(i++)); w.newLine() }
                }
            }
        }
        log.info "Time to write name ranks: $timing"
    }


    private static List<String> flattenArgs(List<File> files, String opt) {
        return files.collect() { File f -> [opt, f.toString()] }.flatten() as List<String>
    }

    protected void runFrontEnd(Set<String> tmpDirs, FrontEnd frontEnd, CHA cha) {
        def platform = options.PLATFORM.value.toString().tokenize("_")[0]
        if (platform != "android" && platform != "java")
            throw new RuntimeException("Unsupported platform: ${platform}")

        def inputArgs = flattenArgs(inputFiles, '-i')
        def deps = flattenArgs(libraryFiles, '-ld')
        List<File> platforms = options.PLATFORMS.value as List<File>
        if (!platforms) {
            throw new RuntimeException("internal option '${options.PLATFORMS.name}' is empty")
        }

        if (!options.APP_REGEX.value) {
            throw new RuntimeException("Internal error: no application regex available for code fact generator.")
        }

        Collection<String> params = ["--application-regex", options.APP_REGEX.value.toString()]

        if (Logger.rootLogger.debugEnabled) {
            params.add("--debug")
        }

        if (platform == "android") {
            params.add("--android")
        }

        if (options.FACT_GEN_CORES.value) {
            params += ["--fact-gen-cores", options.FACT_GEN_CORES.value.toString()]
        }

        List<String> mainClasses = options.MAIN_CLASS.value as List<String>
        if (mainClasses != null && !mainClasses.empty) {
            options.MAIN_CLASS.value.each { String mainClass ->
                params += ["--main", mainClass]
            }
        }

        if (options.FULL_FACTS.value) {
            params += ["--full-facts"]
        }


        if (options.X_FACTS_SUBSET.value) {
            params += ["--facts-subset", options.X_FACTS_SUBSET.value.toString()]
        }

        if (options.EXTRACT_MORE_STRINGS.value) {
            params += ["--extract-more-strings"]
        }

        if (options.DRY_RUN.value) {
            params += ["--no-facts"]
        }

        if (options.X_R_OUT_DIR.value) {
            params += ["--R-out-dir", options.X_R_OUT_DIR.value.toString()]
        }

        if (options.DECODE_APK.value) {
            params += ["--decode-apk"]
        }

        if (options.X_DEX_FACT_GEN.value) {
            params += ["--dex"]
        }

        if (options.SCAN_NATIVE_CODE.value) {
            // The WALA/Dex front-ends currently do not record method strings; using this
            // functionality may introduce some imprecision.
            def check = { AnalysisOption opt ->
                if (opt.value)
                    println "WARNING: Option --${options.SCAN_NATIVE_CODE.name} is not fully compatible with --${opt.name}"
            }
            check(options.X_DEX_FACT_GEN)
            check(options.WALA_FACT_GEN)
            params += ["--scan-native-code"]
        }

        String nativeBackend = options.NATIVE_CODE_BACKEND.value
        if (nativeBackend == DoopAnalysisFamily.NATIVE_BACKEND_BUILTIN) {
            params += ["--native-backend-builtin"]
        } else if (nativeBackend == DoopAnalysisFamily.NATIVE_BACKEND_RADARE) {
            params += ["--native-backend-radare"]
        } else if (nativeBackend == DoopAnalysisFamily.NATIVE_BACKEND_BINUTILS) {
            params += ["--native-backend-binutils"]
        }

        if (options.ONLY_PRECISE_NATIVE_STRINGS.value) {
            params += ["--only-precise-native-strings"]
        }

// Enable this by default
//        if (options.GENERATE_ARTIFACTS_MAP.value) {
//            params += ["--write-artifacts-map"]
//        }

        if (options.X_LEGACY_ANDROID_PROCESSING.value) {
            params += ["--legacy-android-processing"]
        }

        params.addAll(["--log-dir", Doop.doopLog])
        params.addAll(["-d", factsDir.toString()] + inputArgs)
        deps.addAll(platforms.collect { lib -> ["-l", lib.toString()] }.flatten() as Collection<String>)
        params.addAll(deps)

        if (frontEnd == FrontEnd.SOOT) {
            runSoot(platform, deps, platforms, params)
        } else if (frontEnd == FrontEnd.WALA) {
            runWala(platform, deps, platforms, params)
        } else if (frontEnd == FrontEnd.DEX) {
            runDexFactGen(platform, deps, platforms, params, tmpDirs, cha)
        } else {
            println("Unknown front-end: " + frontEnd)
        }
    }

    protected void runSoot(String platform, Collection<String> deps, List<File> platforms, Collection<String> params) {
        params += [ "--full" ]

        if (platform == "android") {
            // This uses all platformLibs.
            // params = ["--android-jars"] + platformLibs.collect({ f -> f.getAbsolutePath() })
            // This uses just platformLibs[0], assumed to be android.jar.
            params.addAll(["--android-jars", platforms.first().absolutePath])
        }

        if (options.SSA.value) {
            params += ["--ssa"]
        }

        // Safety net: jphantom --lenient skips uses that contradict each other,
        // so Soot may still meet a reference no class provides.
        params += ["--allow-phantom"]

        if (options.REPORT_PHANTOMS.value) {
            params += ["--report-phantoms"]
        }

        if (options.X_IGNORE_WRONG_STATICNESS.value) {
            params += ["--ignore-wrong-staticness"]
        }

        if (options.GENERATE_JIMPLE.value) {
            params += ["--generate-jimple"]
        }

        if (options.ALSO_RESOLVE.value) {
            alsoResolve(params, options.ALSO_RESOLVE.value as Collection<String>)
        }
        // Classes that are only reached through reflection are never loaded by
        // Soot unless asked to: resolve every class named in the TamiFlex log.
        def tamiflex = options.TAMIFLEX.value
        if (tamiflex && tamiflex != "dummy") {
            Collection<String> logged = tamiflexClasses(tamiflex as File)
            log.debug "Resolving ${logged.size()} classes named in the TamiFlex log"
            alsoResolve(params, logged)
        }

        File missingClasses = null
        if (options.THOROUGH_FACT_GEN.value) {
            missingClasses = File.createTempFile("fact-gen-missing-classes", ".tmp")
            missingClasses.deleteOnExit()
            params += ["--failOnMissingClasses", missingClasses.absolutePath ]
            // Restarting on fact generation error can only happen reliably in isolated mode.
            if (!options.X_ISOLATE_FACTGEN.value) {
                log.warn "WARNING: Option --${options.THOROUGH_FACT_GEN.name} turns on --${options.X_ISOLATE_FACTGEN.name}"
                options.X_ISOLATE_FACTGEN.value = true
            }
        }

        if (options.X_LOW_MEM.value) {
            params += ["--lowMem"]
        }

        log.debug "Params of soot: ${params.join(' ')}"

        factGenTime = Helper.timing {
            final int MAX_FACTGEN_RUNS = 3
            int factGenRun = 1
            boolean redo = true
            while (redo) {
                ClassLoader loader = null
                try {
                    redo = false
                    String SOOT_MAIN = "org.clyze.doop.soot.Main"
                    if (!JHelper.java9Plus() && options.X_LEGACY_SOOT_INVOCATION.value) {
                        // We invoke the Soot-based fact generator reflectively
                        // using a separate class-loader to be able to support
                        // multiple soot invocations in the same JVM
                        // (server-side). Note that information may be passed
                        // over the different class-loader border but this needs
                        // some careful code (a class "A" in the context of this
                        // class is not the same as "A" in the context of Soot);
                        // see exception handling below for details.
                        //
                        // TODO: Investigate whether this approach may lead to memory
                        // leaks, not only for soot but for all other Java-based tools,
                        // like jphantom.
                        //
                        // SETUP: to enable this mode, edit build.gradle as follows:
                        //
                        // (a) Add soot-fact-generator compile dependency:
                        //     dependencies {
                        //       ...
                        //       compile project(':generators:soot-fact-generator')
                        //       ...
                        //     }
                        //
                        // (b) For big inputs, give appropriate -Xss/-Xmx memory
                        //     parameters via Gradle option 'applicationDefaultJvmArgs'.
                        //
                        loader = ClassPathHelper.copyOfCurrentClasspath(log, this)
                        try {
                            String[] args = params.toArray(new String[params.size()])
                            Helper.execJavaNoCatch(loader, SOOT_MAIN, args)
                        } catch (ClassNotFoundException ex) {
                            throw new RuntimeException("Cannot find Soot-based front end.")
                        }
                    } else {
                        // DOOP_FACTGEN_JVM_ARGS: extra JVM options for the fact generator (e.g. GC logging).
                        String extraJvm = System.getenv("DOOP_FACTGEN_JVM_ARGS")
                        String[] jvmArgs = ([ "-Dfile.encoding=UTF-8" ] + (extraJvm ? extraJvm.tokenize(' ') : [])) as String[]
                        invokeFactGenerator('SOOT_FACT_GEN', Resource.SOOT_FACT_GENERATOR, jvmArgs, params, SOOT_MAIN)
                    }
                    // Check if fact generation must be restarted due to missing classes.
                    if (missingClasses != null && missingClasses.exists()) {
                        String[] extraClasses = missingClasses.readLines() as String[]
                        if (extraClasses.length > 0) {
                            // Retry with classes reported by the front-end.
                            if (factGenRun >= MAX_FACTGEN_RUNS)
                                System.err.println("Too many fact generation restarts, classes still not resolved: " + Arrays.toString(extraClasses))
                            else {
                                redo = true
                                factGenRun += 1
                                println("Restarting fact generation (run #${factGenRun}) with " + extraClasses.length + " more classes: " + Arrays.toString(extraClasses))
                                DoopAnalysis.alsoResolve(params, Arrays.asList(extraClasses))
                                missingClasses.delete()
                            }
                        }
                    }
                } catch (Throwable t) {
                    String msg = "Soot fact generation error (${t.class.name}): ${t.message}"
                    log.debug msg
                    if (isFatal(loader, t))
                        throw new RuntimeException("Fatal error, see log for details: ${t.toString()}")
                    // Fact-gen errors are always tolerated by the front-end: a
                    // single un-buildable method body (e.g. a synthetic lambda in
                    // a shaded library) never aborts the run, so there is nothing
                    // to retry on error. Keep whatever facts were produced and
                    // continue. (The missing-classes restart above is a separate,
                    // resolution-driven retry.) Genuinely fatal errors are rethrown.
                    println "Non-fatal fact generation error; continuing with the facts produced."
                } finally {
                    // Restarting cannot add to current facts: non-deterministic names
                    // from different runs blow up relations (e.g., VarPointsTo).
                    if (redo) {
                        println "Reset facts directory: ${factsDir}"
                        initFactsDir()
                    }
                }
            }
        }
        log.info "Soot fact generation time: ${factGenTime}"
    }

    /** Reads the value of a field of a Throwable object thrown by a
     *  different class loader via an InvocationTargetException.
     *  Since Soot may run in a different class loader, we cannot do
     *  instanceof checks but have to resort to string checks to
     *  find the type of thrown exceptions.
     *
     * @param loader     the class loader
     * @param t          the throwable to check
     * @param className  the name of the (sub-)class of the Throwable
     * @param fieldName  the name of the field
     * @return           the value of the field, or null if the field
     *                   does not exist
     */
    Object getThrowableField(ClassLoader loader, Throwable t, String className, String fieldName) {
        if (t instanceof InvocationTargetException)
            t = ((InvocationTargetException) t).targetException as Throwable
        if (loader == null)
            loader = t.class.classLoader
        if (t.class.name == className) {
            Field classesFld = loader.loadClass(className).getDeclaredField(fieldName)
            classesFld.accessible = true
            return classesFld.get(t)
        }
        return null
    }

    /**
     * Read the 'fatal' field of a DoopErrorCodeException.
     *
     * @param loader  the class loader
     * @param t       the throwable to check
     * @return        the value of the field or false if the field does not exist
     */
    boolean isFatal(ClassLoader loader, Throwable t) {
        Boolean b = getThrowableField(loader, t, 'org.clyze.doop.common.DoopErrorCodeException', 'fatal')
        return b ? b as boolean : false
    }

    /**
     * The classes named in a TamiFlex log: the targets of Class.forName and
     * Class.newInstance entries, and the declaring classes of logged members
     * (entries whose target is a signature "<C: ...>"). Array types are skipped.
     * Log lines are "kind;target;caller;line;...".
     */
    static Collection<String> tamiflexClasses(File log) {
        Set<String> classes = new TreeSet<>()
        log.eachLine { String line ->
            String[] parts = line.split(";", -1)
            if (parts.length < 2) return
            String kind = parts[0], target = parts[1]
            String c = null
            if (kind == "Class.forName" || kind == "Class.newInstance")
                c = target
            else if (target.startsWith("<") && target.contains(":"))
                c = target.substring(1, target.indexOf(":"))
            if (c && !c.contains("[]"))
                classes.add(c)
        }
        return classes
    }

    private static void alsoResolve(Collection<String> params, Collection<String> extraClasses) {
        params.addAll(extraClasses.collect { c -> ["--also-resolve", c] }.flatten() as Collection<String>)
    }

    protected void runWala(String platform, Collection<String> deps, List<File> platforms, Collection<String> params) {
        if ((platform != "android") && (platform != "java")) {
            throw new RuntimeException("Unsupported platform: ${platform}")
        }

        log.debug "Params of wala: ${params.join(' ')}"

        try {
            factGenTime = Helper.timing {
                invokeFactGenerator('WALA_FACT_GEN', Resource.WALA_FACT_GENERATOR, null, params, 'org.clyze.doop.wala.Main')
            }
        } catch(walaError){
            walaError.printStackTrace()
            throw new RuntimeException("Wala fact generation Error: $walaError", walaError)
        }
        log.info "Wala fact generation time: ${factGenTime}"
    }

    protected void runDexFactGen(String platform, Collection<String> deps, List<File> platforms, Collection<String> params, Set<String> tmpDirs, CHA cha) {

        // params += [ "--print-phantoms" ]

        log.debug "Params of dex front-end: ${params.join(' ')}"

        try {
            invokeFactGenerator('DEX_FACT_GEN', Resource.DEX_FACT_GENERATOR, null, params, 'org.clyze.doop.dex.DexInvoker')
        } catch (Exception ex) {
            ex.printStackTrace()
        }
    }

    protected void runPython(Set<String> tmpDirs) {
        Collection<String> params = []
        Collection<String> depArgs = []
        def inputArgs = flattenArgs(inputFiles, '-i')
        def deps = flattenArgs(libraryFiles, '-ld')

        def platform = options.PLATFORM.value.toString().tokenize("_")[0]
        assert platform == "python"

        params += ["--python"]

        if (options.FACT_GEN_CORES.value) {
            params += ["--fact-gen-cores", options.FACT_GEN_CORES.value.toString()]
        }
        if (options.GENERATE_JIMPLE.value) {
            params += ["--generate-ir"]
        }
        if (options.SINGLE_FILE_ANALYSIS.value) {
            params += ["--single-file-analysis"]
        }
        //depArgs = (platformLibs.collect{ lib -> ["-l", lib.toString()] }.flatten() as Collection<String>) + deps
        params = params + inputArgs + depArgs + ["-d", factsDir.toString()]

        log.debug "Params of wala (Python mode): ${params.join(' ')}"

        try {
            factGenTime = Helper.timing {
                invokeFactGenerator('PYTHON_FACT_GEN', Resource.WALA_FACT_GENERATOR, null, params, 'org.clyze.doop.wala.Main')
            }
        } catch(walaError){
            walaError.printStackTrace()
            throw new RuntimeException("Wala fact generation Error: $walaError", walaError)
        }
        log.info "Wala fact generation time: ${factGenTime}"
    }

    /**
     * Multi-release jars (JEP 238, "Multi-Release: true" in the manifest) hold
     * extra versions of classes and resources under META-INF/versions/N/. A
     * JVM of version R loads each entry from the highest N <= R that has it,
     * else from the base; entries only under some N > R do not exist for it.
     * The front ends and jphantom read base entries only, so every
     * multi-release input or library jar is replaced by a flattened copy: the
     * entries exactly as the analyzed platform's JVM sees them (computed by
     * the JDK's own JarFile for that version), without META-INF/versions/.
     * The copy keeps the jar's file name, and facts name inputs by file name
     * (ArtifactScanner.nameArtifacts), so they still name the original jar. Only Java platforms are flattened (java_N, N = R).
     */
    protected void flattenMultiReleaseJars() {
        String platform = options.PLATFORM.value.toString()
        List<String> parts = platform.tokenize("_")
        if (parts.size() < 2 || parts[0] != "java" || !parts[1].isInteger())
            return
        Runtime.Version version = Runtime.Version.parse(parts[1])
        File mrDir = new File(outDir, "multi-release")
        int count = 0
        Closure<List<File>> flatten = { List<File> files ->
            files.collect { File f ->
                String ext = FilenameUtils.getExtension(f.name).toLowerCase()
                if (!['jar', 'zip'].contains(ext) || !f.isFile())
                    return f
                java.util.jar.JarFile jar = new java.util.jar.JarFile(f, false, java.util.zip.ZipFile.OPEN_READ, version)
                try {
                    if (!jar.isMultiRelease())
                        return f
                    File out = new File(new File(mrDir, (count++).toString()), f.name)
                    out.parentFile.mkdirs()
                    int versioned = 0
                    int signature = 0
                    new java.util.zip.ZipOutputStream(new FileOutputStream(out)).withCloseable { zout ->
                        // versionedStream(): base names, contents of the version this JVM would use
                        jar.versionedStream().sorted { a, b -> a.name <=> b.name }.forEach { java.util.jar.JarEntry e ->
                            // the copy is not what was signed: leave the signature out
                            // (a JarFile that verifies would reject the copy)
                            if (isSignatureEntry(e.name)) {
                                signature++
                                return
                            }
                            if (e.realName != e.name)
                                versioned++
                            java.util.zip.ZipEntry ze = new java.util.zip.ZipEntry(e.name)
                            ze.time = 0L
                            zout.putNextEntry(ze)
                            if (!e.directory)
                                jar.getInputStream(e).withCloseable { zout << it }
                            zout.closeEntry()
                        }
                    }
                    log.info "Multi-release jar ${f.name}: ${versioned} entries taken from META-INF/versions/ for Java ${version.feature()} (flattened copy ${out})" +
                             (signature ? ", signature left out (${signature} entries)" : "")
                    return out
                } finally {
                    jar.close()
                }
            }
        }
        options.INPUTS.value = flatten(inputFiles)
        options.LIBRARIES.value = flatten(libraryFiles)
    }

    /** Signature entries of a signed jar (JAR File Specification, "Signed JAR File"). */
    static boolean isSignatureEntry(String name) {
        String n = name.toUpperCase()
        if (!n.startsWith('META-INF/') || n.indexOf('/', 'META-INF/'.length()) >= 0)
            return false
        return n.endsWith('.SF') || n.endsWith('.RSA') || n.endsWith('.DSA') || n.endsWith('.EC') || n.startsWith('META-INF/SIG-')
    }

    /**
     * Complement the program with JPhantom: generate the classes that are
     * referenced but exist nowhere in the inputs, the libraries or the platform.
     * All input and library jars are complemented together, against the
     * analyzed platform (not the JDK running Doop). The input jars are left
     * untouched; the generated classes go into their own library jar
     * (jphantom-phantoms.jar), so facts (Class-Artifact) tell them apart.
     */
    protected void runJPhantom() {
        log.info "-- Running jphantom to generate the missing classes --"

        List<File> jars = (inputFiles + libraryFiles).findAll { File f ->
            String ext = FilenameUtils.getExtension(f.name).toLowerCase()
            if (!['jar', 'zip'].contains(ext)) {
                log.warn "WARNING: jphantom skips ${f} (only .jar/.zip inputs are complemented)"
                return false
            }
            return true
        }
        if (jars.isEmpty()) {
            // e.g. an .apk: nothing JPhantom can complement
            log.info "jphantom skipped: no .jar/.zip inputs"
            return
        }
        List<File> platforms = options.PLATFORMS.value as List<File>
        if (!platforms)
            throw new RuntimeException("internal option '${options.PLATFORMS.name}' is empty")

        File phantomsDir = new File(outDir, "phantoms")
        // With a single input jar, JPhantom also writes the input complemented with the
        // phantoms (by default to ./out.jar) and then deletes the phantom class files
        // unless asked to keep them. Doop only needs the class files: keep them, and
        // send the complemented jar to the output directory (deleted below).
        File complemented = new File(outDir, "jphantom-complemented.jar")
        String[] params = (jars.collect { it.toString() } +
                           ["--classpath", platforms.collect { it.toString() }.join(File.pathSeparator),
                            // real classpaths mix libraries built against different versions
                            // of the same library: skip (and report) contradicting uses
                            "--lenient",
                            "--save-class-files",
                            "-d", phantomsDir.toString(), "-v", "0"] +
                           (jars.size() == 1 ? ["-o", complemented.toString()] : [])) as String[]
        log.debug "Params of jphantom: ${params.join(' ')}"

        // We invoke the main method reflectively to avoid adding jphantom as a compile-time dependency.
        ClassLoader loader = ClassPathHelper.copyOfCurrentClasspath(log, this)
        Helper.execJavaNoCatch(loader, "org.clyze.jphantom.Driver", params)
        complemented.delete()

        // Pack the generated classes as a library jar of their own.
        List<File> classFiles = []
        if (phantomsDir.isDirectory())
            phantomsDir.eachFileRecurse { File f -> if (f.isFile() && f.name.endsWith('.class')) classFiles << f }
        if (classFiles.isEmpty()) {
            log.info "jphantom: no missing classes"
            return
        }
        File phantomsJar = new File(outDir, "jphantom-phantoms.jar")
        new java.util.jar.JarOutputStream(new FileOutputStream(phantomsJar)).withCloseable { jout ->
            classFiles.sort { it.path }.each { File f ->
                String entry = phantomsDir.toPath().relativize(f.toPath()).toString().replace(File.separatorChar, '/' as char)
                jout.putNextEntry(new java.util.jar.JarEntry(entry))
                jout.write(f.bytes)
                jout.closeEntry()
            }
        }
        log.info "jphantom: ${classFiles.size()} missing classes generated into ${phantomsJar}"
        options.LIBRARIES.value = (libraryFiles + [phantomsJar]) as List<File>
    }

    // Generate the text of the "meta" file of the cached facts directory.
    protected String cacheMeta() {
        Collection<String> inputs = DoopAnalysisFamily.getAllInputs(options)
            .collect { it.toString() }
        Collection<String> cacheOptions = options.values().findAll { AnalysisOption<?> opt ->
            opt.forCacheID
        }.collect {
            AnalysisOption<?> opt -> opt.toString()
        }.sort() as List<String>
        return (inputs + cacheOptions).join("\n")
    }

    protected void runHeapDL(List<String> filenames) {

        log.info "Running HeapDL..."

        // Support compressed formats: decompress
        List<String> tmpFiles = []
        List<String> processed = filenames.collect { String heapdl ->
            if (heapdl.toLowerCase().endsWith(".gz")) {
                Path tmpPath = Files.createTempFile("gzip-", ".hprof")
                tmpPath.toFile().deleteOnExit()
                String tmpPathName = tmpPath.toString()
                log.debug "Decompressing ${heapdl} to ${tmpPathName}..."
                FileOps.decompressGzipFile(heapdl, tmpPathName)
                tmpFiles << tmpPathName
                return tmpPathName
            } else {
                return heapdl
            }
        }
        List<String> hprofs = [] as List
        List<String> traces = [] as List
        processed.each {
            if (it.endsWith(".hprof")) {
                log.info "Heap snapshot input: ${it}"
                hprofs << it
            } else {
                log.info "Stack trace input: ${it}"
                traces << it
            }
        }

        try {
            MemoryAnalyser memoryAnalyser = new MemoryAnalyser(hprofs, traces, options.HEAPDL_NOSTRINGS.value ? false : true)
            int n = memoryAnalyser.outputToDir(factsDir, "2ObjH")
            log.info("Generated " + n + " additional facts from memory dump")
        } catch (Exception e) {
            e.printStackTrace()
        }

        // Delete any temporary files created.
        tmpFiles.each { deleteQuietly(new File(it)) }
    }

    protected final void handleImportDynamicFacts() {
        if (options.IMPORT_DYNAMIC_FACTS.value) {
            File f = new File(options.IMPORT_DYNAMIC_FACTS.value.toString())
            if (f.exists()) {
                throw new RuntimeException("Facts file ${f.canonicalPath} already exists, cannot overwrite it with imported file of same name.")
            } else {
                copyFileToDirectory(f, factsDir)
            }
        }
    }

    /**
     * Invokes a fact generator, either in isolated mode (invoked as external Java
     * process) or via reflection. (Choice controlled by X_ISOLATE_FACTGEN option
     * and availability of the fact generator as a library.)
     *
     * @param TAG        the tag to use to mark output (if external process is used)
     * @param jvmArgs    the JVM arguments to use (memory options should be set separately, via properties)
     * @param generator  the generator when bundled as an external program
     * @param params     the fact generator parameters
     * @param mainClass  the main class of the fact generator
     */
    void invokeFactGenerator(String TAG, Resource generator, String[] jvmArgs,
                             Collection<String> params, String mainClass) {
        // Detect if generator main is available.
        def main = null
        try {
            main = Class.forName(mainClass).getDeclaredMethod("main", String[].class)
        } catch(all) {
            if (!options.X_ISOLATE_FACTGEN.value) {
                log.debug "Fact generator main class is not available, rebuild Doop with '${generator}' linked: ${all.message}"
            }
        }

        // Write arguments to file and pass that to the
        // generator. This fixes too-long argument lists.
        Path tmpParams = Files.createTempFile("params-", "")
        tmpParams.toFile().deleteOnExit()
        String argsFile = tmpParams.toString()
        // Some special options should not be passed via the file.
        List<String> specialOpts = ["--python"]
        List<String> args = []
        (new File(argsFile)).withWriterAppend { w -> params.each { String opt ->
            if (specialOpts.contains(opt)) {
                args.add(opt)
            } else {
                w.writeLine(opt)
            }
        } }
        args.addAll([ "--args-file", argsFile ])
        String[] args0 = args as String[]

        if ((!main) || options.X_ISOLATE_FACTGEN.value) {
            invokeExtFactGenerator(TAG, jvmArgs, generator, args0)
        } else {
            try {
                main.invoke(null, [args0] as Object[])
            } catch (ex) {
                ex.printStackTrace()
                throw new RuntimeException("Could not invoke '${generator}' as a linked library, try --${options.X_ISOLATE_FACTGEN.name}: ${ex.message}")
            }
        }
    }

    /**
     * Invoke a fact generator bundled as a JAR in Doop's resources.
     *
     * @param TAG          the tag to use to mark fact generator output
     * @param jvmArgs      the JVM arguments to use (memory options should be set separately, via properties)
     * @param resource     the fact generator JAR
     * @param args         the fact generation arguments
     */
    void invokeExtFactGenerator(String TAG, String[] jvmArgs, Resource resource, String[] args) {
        if (jvmArgs == null)
            jvmArgs = new String[0]

        // Read properties to get JVM arguments for calling the fact generators.
        List<String> jvmMemArgs = []

        String maxHeapSize = System.getProperty("maxHeapSize")
        if (maxHeapSize != null)
            jvmMemArgs.add("-Xmx" + maxHeapSize)

        String stackSize = System.getProperty("stackSize")
        if (stackSize != null)
            jvmMemArgs.add("-Xss" + stackSize)

        String reservedCodeCacheSize = System.getProperty("reservedCodeCacheSize")
        if (reservedCodeCacheSize)
            jvmMemArgs.add("-XX:ReservedCodeCacheSize=" + reservedCodeCacheSize)

        log.debug "Memory JVM args: ${jvmMemArgs}"
        String[] jvmArgs0 = (jvmArgs + jvmMemArgs) as String[]
        Resource.invokeResourceJar(DoopAnalysis.class, log, TAG, jvmArgs0, resource, args)
    }
}
