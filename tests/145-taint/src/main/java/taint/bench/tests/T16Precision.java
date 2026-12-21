package taint.bench.tests;

import taint.bench.*;
import java.util.*;

/**
 * Discriminating pairs for whole-program precision.
 *
 * Every test here is a pair: a LEGITIMATE flow that passes through JDK string plumbing (which a
 * precision strategy must keep), and a POLLUTION case where the sink receives a value that was
 * never derived from this test's source (which the strategy should drop). The pollution cases use
 * the same JDK entry points as the legitimate ones, so an over-eager strategy that drops the
 * legitimate flow is caught by the `_leak` twin.
 *
 * Expected outcomes:
 *   _leak tests must be TP under every configuration (a precision measure that loses them is too aggressive).
 *   _pollution_fp tests are FP under a context-insensitive heap; the ones that 2-object sensitivity turns TN
 *   are listed in the Groovy spec (TestTaint).
 *
 * All sinks here read a value that came through JDK code, never directly from Src. That is what
 * separates this group from T03Strings: there the question is "does the rule exist", here it is
 * "does the finding survive the filter".
 */
public class T16Precision {

    // ---- concat plumbing (StringConcatHelper under Java 9+, StringBuilder under Java 8) ----

    /** Legitimate: this test's own source goes through `+` and reaches the sink. */
    public static void concat_own_leak() {
        String t = Src.str();
        Sink.sink("prefix-" + t + "-suffix");
    }

    /** Pollution: only constants are concatenated. Under ci the shared concat helper brings in every String in the program. */
    public static void concat_constants_pollution_fp() {
        String a = "left";
        String b = "right";
        Sink.sink(a + "-" + b);
    }

    // ---- String.replace / toUpperCase (StringFactory rules fire inside the JDK body) ----

    public static void replace_own_leak() {
        Sink.sink(Src.str().replace('a', 'b').toUpperCase());
    }

    public static void replace_constant_pollution_fp() {
        String c = "constant";
        Sink.sink(c.replace('a', 'b').toUpperCase());
    }

    // ---- Throwable.getMessage (one shared return variable for every exception in the program) ----

    public static void message_own_leak() {
        try {
            throw new IllegalStateException(Src.str());
        } catch (IllegalStateException e) {
            Sink.sink(e.getMessage());
        }
    }

    public static void message_constant_pollution_fp() {
        try {
            throw new IllegalStateException("constant");
        } catch (IllegalStateException e) {
            Sink.sink(e.getMessage());
        }
    }

    // ---- HashMap.get (one HashMap$Node allocation site program-wide) ----

    public static void map_own_leak() {
        Map<String, String> m = new HashMap<String, String>();
        m.put("k", Src.str());
        Sink.sink(m.get("k"));
    }

    public static void map_constants_pollution_fp() {
        Map<String, String> m = new HashMap<String, String>();
        m.put("k", "constant");
        Sink.sink(m.get("k"));
    }

    // ---- A library helper that handles the tainted value in APPLICATION-package library code ----
    // AppHelper is in taint.bench (application scope under --regex): no library code on the path.

    public static void app_helper_leak() {
        Sink.sink(AppHelper.wrap(Src.str()));
    }

    public static void app_helper_constant_pollution_fp() {
        Sink.sink(AppHelper.wrap("constant"));
    }

    // ---- The honest negative: a flow whose only carrier is a value built inside the JDK ----
    // The tainted value is only ever held by a JDK-allocated object (a String built inside
    // String.valueOf(char[])); no application allocation carries it. The valueOf(char[]) summary
    // carries it at the application call site; a precision measure that drops every JDK-built value
    // would lose it. Named _leak: whatever turns it FN is too aggressive.
    public static void jdk_built_value_leak() {
        char[] cs = Src.str().toCharArray();
        String rebuilt = String.valueOf(cs);
        Sink.sink(rebuilt);
    }

    public static void run() {
        concat_own_leak(); concat_constants_pollution_fp();
        replace_own_leak(); replace_constant_pollution_fp();
        message_own_leak(); message_constant_pollution_fp();
        map_own_leak(); map_constants_pollution_fp();
        app_helper_leak(); app_helper_constant_pollution_fp();
        jdk_built_value_leak();
    }
}
