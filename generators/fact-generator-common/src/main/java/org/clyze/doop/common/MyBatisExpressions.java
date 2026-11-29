package org.clyze.doop.common;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The property paths a MyBatis mapper XML reads. MyBatis evaluates
 * <ul>
 *   <li>{@code #{path,jdbcType=...}}: a property path into the statement's parameter
 *       object (MetaObject: getters, fields, Map entries),</li>
 *   <li>{@code ${expr}}, {@code <if test>}, {@code <when test>}, {@code <bind value>}
 *       and {@code <foreach collection>}: OGNL expressions, whose property chains
 *       read the same objects (OgnlRuntime: getters, Map entries) and may call
 *       methods ({@code list.size()}).</li>
 * </ul>
 * A path is a chain of segments; a segment is a property name or a no-argument
 * method call ({@code size()}). Chains whose first segment is an OGNL keyword,
 * literals, string contents, static references ({@code @Class@member}) and
 * indexing ({@code a[0]}, which ends a chain) are not paths. The logic resolves
 * each chain against the parameter objects that reach the statement call.
 */
final class MyBatisExpressions {

    private static final Set<String> KEYWORDS = new HashSet<>(Arrays.asList(
        "and", "or", "not", "null", "true", "false", "eq", "neq", "lt", "gt", "lte", "gte",
        "in", "instanceof", "new", "bor", "xor", "band", "shl", "shr", "ushr"));

    private MyBatisExpressions() { }

    /** A path: its text (segments joined by '.', calls ending in "()") and its segments. */
    static final class Path {
        final String text;
        final List<String> names = new ArrayList<>();
        final List<Boolean> calls = new ArrayList<>();
        Path(List<String> names, List<Boolean> calls) {
            this.names.addAll(names);
            this.calls.addAll(calls);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < names.size(); i++) {
                if (i > 0) sb.append('.');
                sb.append(names.get(i));
                if (calls.get(i)) sb.append("()");
            }
            this.text = sb.toString();
        }
    }

    /** The paths of a text node: those of each #{...} and each ${...}. */
    static List<Path> ofText(String text) {
        List<Path> paths = new ArrayList<>();
        int i = 0;
        while (i < text.length() - 1) {
            char c = text.charAt(i);
            if ((c == '#' || c == '$') && text.charAt(i + 1) == '{') {
                int end = text.indexOf('}', i + 2);
                if (end < 0) break;
                String body = text.substring(i + 2, end);
                if (c == '#') {
                    // #{property,javaType=...,jdbcType=...}: the property is a path.
                    int comma = body.indexOf(',');
                    paths.addAll(ofOgnl(comma < 0 ? body : body.substring(0, comma)));
                } else
                    paths.addAll(ofOgnl(body));
                i = end + 1;
            } else
                i++;
        }
        return paths;
    }

    /** The property chains of an OGNL expression. */
    static List<Path> ofOgnl(String expr) {
        List<Path> paths = new ArrayList<>();
        int n = expr.length(), i = 0;
        while (i < n) {
            char c = expr.charAt(i);
            if (c == '\'' || c == '"') {
                // a string literal
                int end = expr.indexOf(c, i + 1);
                i = end < 0 ? n : end + 1;
            } else if (c == '@') {
                // @Class@member: a static reference
                int second = expr.indexOf('@', i + 1);
                i = second < 0 ? n : second + 1;
                while (i < n && Character.isJavaIdentifierPart(expr.charAt(i))) i++;
            } else if (Character.isDigit(c)) {
                while (i < n && (Character.isLetterOrDigit(expr.charAt(i)) || expr.charAt(i) == '.')) i++;
            } else if (Character.isJavaIdentifierStart(c)) {
                List<String> names = new ArrayList<>();
                List<Boolean> calls = new ArrayList<>();
                boolean first = true, keyword = false;
                while (true) {
                    int start = i;
                    while (i < n && Character.isJavaIdentifierPart(expr.charAt(i))) i++;
                    String name = expr.substring(start, i);
                    if (first && KEYWORDS.contains(name)) { keyword = true; break; }
                    first = false;
                    int j = skipSpaces(expr, i);
                    boolean call = j < n && expr.charAt(j) == '(';
                    if (call) {
                        int close = matching(expr, j);
                        // the arguments are expressions of their own
                        paths.addAll(ofOgnl(expr.substring(j + 1, Math.max(j + 1, close))));
                        i = close < 0 ? n : close + 1;
                    }
                    names.add(name);
                    calls.add(call);
                    j = skipSpaces(expr, i);
                    if (j < n && expr.charAt(j) == '.') {
                        int k = skipSpaces(expr, j + 1);
                        if (k < n && Character.isJavaIdentifierStart(expr.charAt(k))) { i = k; continue; }
                    }
                    break;
                }
                if (!keyword && !names.isEmpty())
                    paths.add(new Path(names, calls));
            } else
                i++;
        }
        return paths;
    }

    private static int skipSpaces(String s, int i) {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        return i;
    }

    private static int matching(String s, int open) {
        int depth = 0;
        for (int i = open; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') depth++;
            else if (c == ')' && --depth == 0) return i;
        }
        return -1;
    }

    /** The getter suffix of a property, as MyBatis's PropertyNamer derives it back. */
    static String capitalized(String name) {
        if (name.length() > 1 && Character.isUpperCase(name.charAt(1)))
            return name;
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
