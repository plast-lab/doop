package taint.bench;

/** Taint sinks. Registration (which argument index is sensitive) is in taint-spec.tsv. */
public class Sink {
    public static void sink(String s) { }
    public static void sinkObj(Object o) { }
    public static void sinkInt(int i) { }
    public static void sinkChars(char[] c) { }
    public static void sinkBytes(byte[] b) { }
    /** Only argument index 1 is registered as a sink. */
    public static void sinkArg1(String notSensitive, String sensitive) { }
    /** Flagged TaintSinkAppOnly: a sink only at application call sites. */
    public static void libSink(String s) { }
    /** Registered with TaintSinkAnyActualParam: every argument is sensitive. */
    public static void log(String a, String b) { }
    /** last and lastInst are registered as TaintSinkField. */
    public static class Sess { public static String last; public String lastInst; }
}
