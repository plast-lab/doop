package org.clyze.doop.core

import groovy.transform.CompileStatic
import groovy.util.logging.Log4j
import java.nio.file.Files
import java.nio.file.Paths
import java.util.stream.Stream
import org.apache.commons.io.FileUtils
import org.clyze.doop.common.CHA
import org.clyze.doop.common.Database
import org.clyze.doop.common.FieldInfo
import org.clyze.doop.common.ParquetFacts
import org.clyze.doop.common.PredicateFile
import org.clyze.utils.Helper
import static org.clyze.doop.core.FactGenerator0.PredicateFile0.*

// This fact generator handles facts that do not need front-end/IR information.
@Log4j
@CompileStatic
class FactGenerator0 {

    private static final int KEEP_SPEC_COLUMNS = 5

    private File factsDir

    private enum PredicateFile0 {
        KEEP_CLASS("KeepClass"),
        KEEP_METHOD("KeepMethod"),
        KEEP_CLASS_MEMBERS("KeepClassMembers"),
        KEEP_CLASSES_WITH_MEMBERS("KeepClassesWithMembers"),
        MAIN_CLASS("MainClass"),
        ROOT("RootCodeElement"),
        SENSITIVE_LAYOUT_CONTROL("SensitiveLayoutControl"),
        TAINTSPEC("TaintSpec"),
        TAINT_SPEC_ENTRY("TaintSpecEntry"),
        TAMIFLEX("Tamiflex");

        private final String name

        PredicateFile0(String name) { this.name = name }
    }

    // A map from rule-hash to (type, number-of-matches). Used to detect bad 'keep' input.
    private Map<String, Map<String, Integer> > ruleCounts = new HashMap<String, Map<String, Integer> >()

    FactGenerator0(File factsDir) {
        this.factsDir = factsDir
    }

    private File factsFile(String s) { new File(factsDir, s + ".facts") }

    void writeMainClassFacts(def mainClass) {
        if (mainClass) {
            factsFile(MAIN_CLASS.name).withWriterAppend { w ->
                mainClass.each { w.writeLine(it as String) }
            }
        }
    }

    void writeTamiflexFacts(File origTamFile) {
        factsFile(TAMIFLEX.name).withWriter { w ->
            origTamFile.eachLine { line ->
                String fact = tamiflexFact(line)
                if (fact != null)
                    w << fact << "\n"
            }
        }
    }

    /**
     * One line of a TamiFlex log, "Kind.method;target;CallerClass.callerMethod;line;metadata;hash",
     * as a Tamiflex.facts row: kind class, kind method, target, caller class, caller method
     * and line (0 when the log has none). The target is everything between the first field
     * and the last four: an array class in JVM form ("[Ljava.lang.Class;") contains the
     * separator. Array classes are written as Doop names them ("java.lang.Class[]").
     * Returns null for a line that is not a TamiFlex entry.
     */
    static String tamiflexFact(String line) {
        String[] f = line.split(';', -1)
        if (f.length < 6)
            return null
        int n = f.length
        String kind = f[0]
        String target = jvmArrayToDoop(f[1..(n - 5)].join(';'))
        String caller = f[n - 4]
        String lineNo = f[n - 3] ?: '0'
        int k = kind.indexOf('.')
        int c = caller.lastIndexOf('.')
        if (k < 0 || c < 0)
            return null
        return [kind.substring(0, k), kind.substring(k + 1), target,
                caller.substring(0, c), caller.substring(c + 1), lineNo].join('\t')
    }

    private static final Map<String, String> PRIMITIVE_DESCRIPTORS =
            [B: 'byte', C: 'char', D: 'double', F: 'float', I: 'int', J: 'long', S: 'short', Z: 'boolean']

    /**
     * "[[Ljava.lang.String;" as "java.lang.String[][]", "[B" as "byte[]", and
     * "java.lang.String[];" (an array name followed by a stray separator, as some
     * logs have it) as "java.lang.String[]"; other names unchanged.
     */
    static String jvmArrayToDoop(String name) {
        if (!name.startsWith('['))
            return name.endsWith('[];') ? name.substring(0, name.length() - 1) : name
        int dims = 0
        while (dims < name.length() && name.charAt(dims) == ('[' as char))
            dims++
        String elem = name.substring(dims)
        String type
        if (elem.startsWith('L') && elem.endsWith(';'))
            type = elem.substring(1, elem.length() - 1)
        else if (PRIMITIVE_DESCRIPTORS.containsKey(elem))
            type = PRIMITIVE_DESCRIPTORS[elem]
        else
            return name
        return type + ('[]' * dims)
    }

    private void fillCHAFromSootFacts(CHA cha) {
		String supFile = "${factsDir}/${PredicateFile.DIRECT_SUPER_CLASS.toString()}.facts"
		log.info "Importing non-dex class type hierarchy from ${supFile}"
		Helper.forEachLineIn(supFile, { String line ->
			def parts = line.tokenize('\t')
			cha.registerSuperClass(parts[0], parts[1])
		})

		String fieldFile = "${factsDir}/${PredicateFile.FIELD_SIGNATURE.toString()}.facts"
		log.info "Importing non-dex fields from ${fieldFile}"
		Map<String, List<FieldInfo> > fields = [:].withDefault { [] }
		Helper.forEachLineIn(fieldFile, { String line ->
			def parts = line.tokenize('\t')
			String declType = parts[1]
			String name = parts[2]
			String type = parts[3]
			List<FieldInfo> info = fields.get(declType)
			info.add(new FieldInfo(type, name))
			fields.put(declType, info)
		})
		fields.each { declType, fs -> cha.registerDefinedClassFields(declType, fs) }
    }

    // The extra sensitive controls are given as a String
    // "id1,type1,parentId1,id2,type2,parentId2,...".
    void writeExtraSensitiveControls(String controls) {
        if (controls == "") {
            return
        }

        final String DELIM = ","
        String[] parts = controls.split(DELIM)
        int partsLen = parts.length
        if (partsLen % 3 != 0) {
            log.error("Extra sensitive controls list size is " + partsLen + ", not a multiple of 3: \"" + controls + "\"")
            return
        }
        for (int i = 0; i < partsLen; i += 3) {
            String control = parts[i] + DELIM + parts[i+1] + DELIM + parts[i+2]
            try {
                long controlId = Long.parseLong(parts[i])
                String typeId = parts[i+1].trim()
                long parentId = Long.parseLong(parts[i+2])
                log.info "Adding sensitive layout control: ${control}"
                factsFile(PredicateFile.SENSITIVE_LAYOUT_CONTROL.toString()).withWriterAppend { w ->
                    w << controlId + "\t" + typeId + "\t" + parentId + "\n"
                }
            } catch (Exception ex) {
                log.warn "WARNING: Ignoring control: ${control} (exception: '${ex.message}')"
            }
        }
    }

    /**
     * Write the 'keep' specification for entry points.
     *
     * @param specPath   the specification file path
     */
    void writeKeepSpec(String specPath) {
        if (specPath == null)
            return

        if ((new File(specPath)).exists()) {
            log.info "Reading specification from: ${specPath}"
            Files.lines(Paths.get(specPath)).withCloseable { Stream<String> stream ->
                try {

                    Database db = new Database(factsDir.canonicalPath)
                    stream.forEach ({ String s -> processKeepSpecLine(db, s) } as java.util.function.Consumer<String>)
                    db.flush()
                    db.close()

                    ruleCounts.each { ruleHash, typeCounts ->
                        int counts = (new HashSet<Integer>(typeCounts.values())).size()
                        if (counts > 1) {
                            log.warn "WARNING: Rule ${ruleHash} matches different member counts for different types: ${typeCounts}"
                        }
                    }
                    ruleCounts.clear()
                } catch (IOException ex) {
                    log.error "Error writing entry point: ${ex.message}"
                }
            }
        } else
            log.warn "WARNING: Cannot read keep specification: ${specPath}"
    }

    /**
     * The main processor for keep specification lines.
     *
     * @param db     the database object to use for writing
     * @param line   the text line to process
     */
    private void processKeepSpecLine(Database db, String line) {
        String[] fields = line.split("\t")

        if (fields.length != KEEP_SPEC_COLUMNS) {
            log.warn("WARNING: Malformed line (should be $KEEP_SPEC_COLUMNS columns): $line")
            return
        } else
            log.debug "Processing line: $fields"

        String elementId = fields[3]
        switch (fields[0]) {
            case "ROOT":
                factsFile(ROOT.name).withWriterAppend { it << (elementId + "\n") }
                break
            case "KEEP":
                factsFile(KEEP_METHOD.name).withWriterAppend { it << (elementId + "\n") }
                break
            case "TAINT":
                factsFile(TAINTSPEC.name).withWriterAppend { it << (fields[1] + "\t" + fields[2] + "\t" + elementId + "\n") }
                break
            case "REMOVE":
            case "OBFUSCATE":
                log.warn "WARNING: Ignoring line, not useful for analysis: $line"
                break
            case "KEEP_CLASS":
                factsFile(KEEP_CLASS.name).withWriterAppend { it << (elementId + "\n") }
                break
            case "KEEP_CLASS_MEMBERS":
                factsFile(KEEP_CLASS_MEMBERS.name).withWriterAppend { it << (elementId + "\n") }
                break
            case "KEEP_CLASSES_WITH_MEMBERS":
                factsFile(KEEP_CLASSES_WITH_MEMBERS.name).withWriterAppend { it << (elementId + "\n") }
                break
            default:
                log.warn "WARNING: Unsupported spec line: ${line}"
        }
    }

    /**
     * Initialize all output fact files.
     */
    /**
     * The kinds a taint specification (--taint-spec) may use -- the source, sink,
     * sanitizer and transfer relations of addons/information-flow/declarations.dl --
     * and the columns each takes after the kind: 'label' (free text), 'index' (a
     * parameter index) and 'id' (a method, field or type id, or a regex over them).
     */
    private static final Map<String, List<String>> TAINT_SPEC_SHAPES = [
        TaintSourceReturn: ['label', 'id'],
        TaintSourceFormalParam: ['label', 'index', 'id'],
        TaintSourceActualParam: ['label', 'index', 'id'],
        TaintSourceBase: ['label', 'id'],
        TaintSourceThis: ['label', 'id'],
        TaintSourceField: ['label', 'id'],
        TaintSourceType: ['label', 'id'],
        TaintSinkActualParam: ['label', 'index', 'id'],
        TaintSinkAnyActualParam: ['label', 'id'],
        TaintSinkBase: ['label', 'id'],
        TaintSinkReturn: ['label', 'id'],
        TaintSinkField: ['label', 'id'],
        TaintSanitizer: ['id'],
        TaintTransferBaseToReturn: ['id'],
        TaintTransferBaseToActualParam: ['id'],
        TaintTransferActualParamToBase: ['index', 'id'],
        TaintTransferActualParamElementsToBase: ['index', 'id'],
        TaintTransferActualParamElementsToReturn: ['index', 'id'],
        TaintTransferActualParamToReturn: ['id'],
        TaintTransferAppOnly: ['id'],
        TaintSourceAppOnly: ['id'],
        TaintSinkAppOnly: ['id']
    ]

    /** An id column is a regex when it holds a regex operator that no Doop id
     *  contains: the dot and the dollar are id characters, a '[' only as the
     *  array suffix '[]'. */
    private static boolean isTaintSpecPattern(String id) {
        return (id =~ /[*+?|^{}\\]|\[(?!\])/).find()
    }

    /**
     * Reads a taint specification and writes its entries as TaintSpecEntry facts:
     * kind, three payload columns (padded with "") and a pattern flag ("1" when the
     * id column is a regex). The logic (addons/information-flow/spec.dl) dispatches
     * each entry to its relation. Malformed lines are reported and skipped.
     *
     * @param specPath   the specification file
     */
    void writeTaintSpec(String specPath) {
        File spec = new File(specPath)
        if (!spec.exists()) {
            log.warn "WARNING: Cannot read taint specification: ${specPath}"
            return
        }
        log.info "Reading taint specification from: ${specPath}"
        int entries = 0
        // Written afresh, never appended: on reused facts the existing file may be
        // a hard link into the reused directory, which must not be modified.
        File out = factsFile(TAINT_SPEC_ENTRY.name)
        out.delete()
        ParquetFacts.deleteParquet(factsDir, TAINT_SPEC_ENTRY.name)
        out.withWriter { w ->
            spec.eachLine { String line, int lineNo ->
                String trimmed = line.trim()
                if (!trimmed || trimmed.startsWith('#'))
                    return
                String[] fields = line.split('\t')
                String kind = fields[0].trim()
                List<String> shape = TAINT_SPEC_SHAPES[kind]
                if (shape == null) {
                    log.warn "WARNING: taint spec ${specPath}:${lineNo}: unknown kind '${kind}', line ignored"
                    return
                }
                if (fields.length != shape.size() + 1) {
                    log.warn "WARNING: taint spec ${specPath}:${lineNo}: ${kind} takes ${shape.size()} columns (${shape.join(', ')}), found ${fields.length - 1}, line ignored"
                    return
                }
                List<String> cols = (1..shape.size()).collect { fields[it].trim() }
                int indexPos = shape.indexOf('index')
                if (indexPos >= 0 && !(cols[indexPos] ==~ /\d+/)) {
                    log.warn "WARNING: taint spec ${specPath}:${lineNo}: index '${cols[indexPos]}' is not a number, line ignored"
                    return
                }
                String pattern = isTaintSpecPattern(cols[shape.indexOf('id')]) ? '1' : '0'
                while (cols.size() < 3)
                    cols << ''
                w.writeLine(([kind] + cols + [pattern]).join('\t'))
                entries++
            }
        }
        log.info "Taint specification: ${entries} entries"
    }

    void touch() {
        values().each {
            FileUtils.touch(factsFile(it.name))
        }
    }
}
