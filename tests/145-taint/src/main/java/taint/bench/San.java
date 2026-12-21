package taint.bench;

/** Sanitizers. Which of these are registered as TaintSanitizer is in taint-spec.tsv. */
public class San {
    public static String stash;

    /** Registered sanitizer that transforms its input. */
    public static String clean(String s) { return s.replace("<", "&lt;"); }

    /** Registered sanitizer that is a pass-through (tests that the spec, not the body, decides). */
    public static String identity(String s) { return s; }

    /** Registered sanitizer that leaks its argument through a static field. */
    public static String cleanStore(String s) { stash = s; return "ok"; }

    /** Registered sanitizer that takes and returns a heap object. */
    public static Box cleanBox(Box b) { return b; }

    /** Registered sanitizer whose body passes its argument to a sink. */
    public static String cleanAndLog(String s) { Sink.sink(s); return "ok"; }

    /** Registered sanitizer on a heap object, identity. */
    public static Secret identitySecret(Secret s) { return s; }

    /** NOT registered: looks like a sanitizer but must not cut taint. */
    public static String fakeClean(String s) { return s.trim(); }
}
