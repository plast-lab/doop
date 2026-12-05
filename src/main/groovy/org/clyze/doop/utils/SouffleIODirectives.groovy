package org.clyze.doop.utils

import groovy.transform.CompileStatic
import groovy.util.logging.Log4j
import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * Rewrites the .input and .output directives of a preprocessed Souffle
 * program for Parquet facts and outputs. Souffle has no switch for the
 * default IO type of all relations, so every directive must say IO=parquet.
 *
 * <p>An input that reads R.facts (IO=file, the default) reads R.parquet
 * instead, with check_names=false: the facts columns are named c0, c1, ...
 * and Souffle matches them to the attributes by position.
 *
 * <p>An output written as CSV (IO=file, the default) is written as
 * R.parquet with the given compression, except the relations Doop reads
 * back after the analysis (KEEP_CSV_OUTPUTS) and outputs that write .facts
 * files for a later analysis.
 */
@CompileStatic
@Log4j
class SouffleIODirectives {

    /** Outputs that Doop's post-processing reads as CSV. */
    static final Set<String> KEEP_CSV_OUTPUTS = ['Stats_Metrics', 'Stats_Metrics_Float', 'Sanity'] as Set<String>

    private static final Pattern DIRECTIVE = Pattern.compile(
            '^(\\s*)\\.(input|output)\\s+([A-Za-z_?][\\w.?]*)\\s*(?:\\((.*)\\))?\\s*$')

    static String rewrite(String program, boolean parquetInputs, boolean parquetOutputs, String compression) {
        StringBuilder sb = new StringBuilder(program.length() + 4096)
        int inputs = 0, outputs = 0
        program.eachLine { String line ->
            String out = line
            Matcher m = DIRECTIVE.matcher(line)
            if (m.matches()) {
                String kind = m.group(2)
                if (kind == 'input' && parquetInputs) {
                    String r = rewriteInput(m.group(1), m.group(3), m.group(4))
                    if (r != null) { out = r; inputs++ }
                } else if (kind == 'output' && parquetOutputs) {
                    String r = rewriteOutput(m.group(1), m.group(3), m.group(4), compression)
                    if (r != null) { out = r; outputs++ }
                }
            } else if (line.trim().startsWith('.input') && parquetInputs) {
                log.warn "WARNING: Parquet facts: directive not rewritten: ${line.trim()}"
            }
            sb.append(out).append('\n')
        }
        log.info "Parquet IO: ${inputs} input and ${outputs} output directive(s) rewritten"
        return sb.toString()
    }

    /**
     * With the facts cache (--facts-cache), adds to every input directive
     * that reads one of the given facts files (R.facts, IO=file) one more
     * directive per slot, reading facts-cache/SLOT/R.facts: Souffle unions the
     * rows of all the directives of a relation. Souffle allows one input
     * directive per relation inside a component (.comp): the files of such
     * directives, and those of inputs that are not among the given files,
     * are added to {@code skipped} instead (Doop checks that the cache
     * entries have no rows in them).
     */
    static String addFactsCacheInputs(String program, int slots, Set<String> files, Set<String> skipped) {
        StringBuilder sb = new StringBuilder(program.length() + 65536)
        int added = 0
        int depth = 0
        program.eachLine { String line ->
            sb.append(line).append('\n')
            int lineDepth = depth
            depth += braceBalance(line)
            Matcher m = DIRECTIVE.matcher(line)
            if (!m.matches() || m.group(2) != 'input')
                return
            Map<String, String> params = parseParams(m.group(4))
            if (params == null)
                return
            String io = unquote(params['IO'])
            if (io != null && io != 'file')
                return
            String filename = unquote(params['filename']) ?: (m.group(3) + '.facts')
            if (!(filename in files)) {
                // Not a relation of the cache entries (e.g. written by Doop itself, or
                // with no Parquet schema): Doop checks that no entry has rows in it.
                if (filename.endsWith('.facts'))
                    skipped << filename
                return
            }
            if (lineDepth > 0) {
                skipped << filename
                return
            }
            for (int i = 0; i < slots; i++) {
                Map<String, String> np = new LinkedHashMap<>(params)
                np['filename'] = '"' + org.clyze.doop.core.FactsCache.SLOTS_DIR + '/' + i + '/' + filename + '"'
                sb.append(format(m.group(1), 'input', m.group(3), np)).append('\n')
                added++
            }
        }
        log.info "Facts cache: ${added} input directive(s) added for ${slots} slot(s)" +
                 (skipped ? "; ${skipped.size()} other input(s) not read from the cache" : "")
        return sb.toString()
    }

    /** The braces a line opens minus those it closes, outside strings and comments. */
    private static int braceBalance(String line) {
        int b = 0
        boolean inString = false
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i)
            if (inString) {
                if (c == ('\\' as char)) i++
                else if (c == ('"' as char)) inString = false
            } else if (c == ('"' as char)) inString = true
            else if (c == ('/' as char) && i + 1 < line.length() && line.charAt(i + 1) == ('/' as char)) break
            else if (c == ('{' as char)) b++
            else if (c == ('}' as char)) b--
        }
        return b
    }

    private static String rewriteInput(String indent, String rel, String paramText) {
        Map<String, String> params = parseParams(paramText)
        if (params == null)
            return null
        String io = unquote(params['IO'])
        if (io != null && io != 'file')
            return null
        String filename = unquote(params['filename'])
        if (filename != null && !filename.endsWith('.facts'))
            return null
        Map<String, String> np = new LinkedHashMap<>()
        np['IO'] = 'parquet'
        if (filename != null)
            np['filename'] = '"' + filename.substring(0, filename.length() - '.facts'.length()) + '.parquet"'
        np['check_names'] = 'false'
        params.each { String k, String v -> if (!(k in ['IO', 'filename', 'delimiter'])) np[k] = v }
        return format(indent, 'input', rel, np)
    }

    private static String rewriteOutput(String indent, String rel, String paramText, String compression) {
        Map<String, String> params = parseParams(paramText)
        if (params == null)
            return null
        String io = unquote(params['IO'])
        if (io != null && io != 'file')
            return null
        String filename = unquote(params['filename'])
        if (filename != null && !filename.endsWith('.csv'))
            return null
        String simpleName = rel.substring(rel.lastIndexOf('.') + 1)
        if (simpleName in KEEP_CSV_OUTPUTS || (filename != null && filename.substring(0, filename.length() - 4) in KEEP_CSV_OUTPUTS))
            return null
        Map<String, String> np = new LinkedHashMap<>()
        np['IO'] = 'parquet'
        if (filename != null)
            np['filename'] = '"' + filename.substring(0, filename.length() - '.csv'.length()) + '.parquet"'
        np['compression'] = compression ?: 'zstd'
        params.each { String k, String v -> if (!(k in ['IO', 'filename', 'delimiter', 'compression'])) np[k] = v }
        return format(indent, 'output', rel, np)
    }

    private static String format(String indent, String kind, String rel, Map<String, String> params) {
        return indent + '.' + kind + ' ' + rel + '(' + params.collect { k, v -> "${k}=${v}" }.join(', ') + ')'
    }

    private static String unquote(String v) {
        if (v == null)
            return null
        return (v.length() >= 2 && v.startsWith('"') && v.endsWith('"')) ? v.substring(1, v.length() - 1) : v
    }

    /** key=value pairs separated by commas outside quotes, or null if malformed. */
    private static Map<String, String> parseParams(String text) {
        Map<String, String> params = new LinkedHashMap<>()
        if (text == null || text.trim().isEmpty())
            return params
        List<String> parts = []
        StringBuilder cur = new StringBuilder()
        boolean inQuote = false
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i)
            if (c == ('\\' as char) && inQuote && i + 1 < text.length()) {
                cur.append(c).append(text.charAt(++i))
                continue
            }
            if (c == ('"' as char))
                inQuote = !inQuote
            if (c == (',' as char) && !inQuote) {
                parts << cur.toString()
                cur.setLength(0)
            } else
                cur.append(c)
        }
        if (inQuote)
            return null
        parts << cur.toString()
        for (String p : parts) {
            int eq = p.indexOf('=')
            if (eq < 0)
                return null
            params[p.substring(0, eq).trim()] = p.substring(eq + 1).trim()
        }
        return params
    }
}
