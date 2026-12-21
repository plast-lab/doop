package taint.bench.tests;

import taint.bench.*;

/** Sanitizer semantics: no MOCK taint value leaves through a sanitizer's return; arguments flow in normally; marked real objects pass. */
public class T08Sanitizers {

    static boolean flag = System.currentTimeMillis() > 0;

    public static void sanitized_safe() {
        Sink.sink(San.clean(Src.str()));
    }

    public static void sanitized_copy_safe() {
        String t = Src.str();
        String c = San.clean(t);
        Sink.sink(c);
    }

    /** The original variable, not the sanitized copy, reaches the sink. */
    public static void original_after_sanitize_leak() {
        String t = Src.str();
        San.clean(t);
        Sink.sink(t);
    }

    /** Declared sanitizer with a pass-through body: the declaration wins. */
    public static void identity_sanitizer_safe() {
        Sink.sink(San.identity(Src.str()));
    }

    /** Sanitizer stashes its argument in a static field. Arguments flow into the body, so the stash is tainted. */
    public static void sanitizer_side_channel_leak() {
        San.cleanStore(Src.str());
        Sink.sink(San.stash);
    }

    /** Heap objects do pass through sanitizers; the tainted field stays tainted. */
    public static void sanitizer_object_field_leak() {
        Box b = new Box();
        b.v = Src.str();
        Box c = San.cleanBox(b);
        Sink.sink(c.v);
    }

    /** Sanitizer body passes its argument to a sink: the sink site is inside San.cleanAndLog. */
    public static void sanitizer_calls_sink_leak() {
        San.cleanAndLog(Src.str());
    }

    /** A MARKED real object (Src.secret() allocates it) passes through an identity sanitizer unchanged. */
    public static void sanitizer_marked_object_fp() {
        Secret s = Src.secret();
        San.identitySecret(s).leak();
    }

    public static void one_path_unsanitized_leak() {
        String t = Src.str();
        String s = flag ? San.clean(t) : t;
        Sink.sink(s);
    }

    public static void sanitized_then_concat_leak() {
        String t = Src.str();
        Sink.sink(San.clean(t) + t);
    }

    /** The sanitized value is concatenated: every invokedynamic concat result in the program aliases the others (see note). */
    public static void sanitized_concat_fp() {
        Sink.sink(San.clean(Src.str()) + "x");
    }

    /** Sanitizer applied inside a helper, result returned. */
    public static void sanitize_in_helper_safe() {
        Sink.sink(helper(Src.str()));
    }
    private static String helper(String s) { return San.clean(s); }

    public static void run() {
        sanitized_safe(); sanitized_copy_safe(); original_after_sanitize_leak(); identity_sanitizer_safe();
        sanitizer_side_channel_leak(); sanitizer_object_field_leak(); sanitizer_calls_sink_leak();
        sanitizer_marked_object_fp(); one_path_unsanitized_leak();
        sanitized_then_concat_leak(); sanitized_concat_fp(); sanitize_in_helper_safe();
    }
}
