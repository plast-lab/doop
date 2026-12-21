package taint.bench.tests;

import taint.bench.*;

/** String operations: the StringFactory rules, Appendable rules, and explicit transfer lists. */
public class T03Strings {

    public static void concat_plus_leak() {
        Sink.sink(Src.str() + "x");            // StringBuilder chain (Java 8) or invokedynamic (Java 9+)
    }

    public static void concat_plus_prefix_leak() {
        Sink.sink("x" + Src.str());
    }

    public static void concat_method_leak() {
        Sink.sink(Src.str().concat("x"));      // receiver is tainted
    }

    public static void concat_param_miss() {
        Sink.sink("x".concat(Src.str()));      // only the parameter is tainted; no param->ret rule for String
    }

    public static void substring_leak() {
        Sink.sink(Src.str().substring(1));
    }

    public static void trim_leak() {
        Sink.sink(Src.str().trim());
    }

    public static void to_upper_leak() {
        Sink.sink(Src.str().toUpperCase());
    }

    public static void replace_leak() {
        Sink.sink(Src.str().replace("a", "b"));
    }

    public static void to_string_leak() {
        Sink.sink(Src.str().toString());
    }

    public static void object_to_string_leak() {
        Object o = Src.str();
        Sink.sink(o.toString());               // receiver has static type Object
    }

    public static void value_of_leak() {
        Sink.sink(String.valueOf((Object) Src.str()));   // JDK body: obj.toString() -> String.toString() returns this
    }

    public static void format_leak() {                   // String.format transfer: tainted element of the varargs array
        Sink.sink(String.format("%s", Src.str()));
    }

    public static void split_leak() {
        Sink.sink(Src.str().split(",")[0]);
    }

    public static void to_char_array_leak() {
        Sink.sinkChars(Src.str().toCharArray());
    }

    public static void chars_roundtrip_leak() {         // new String(char[]) constructor transfer
        Sink.sink(new String(Src.str().toCharArray()));
    }

    public static void get_bytes_leak() throws Exception {
        Sink.sinkBytes(Src.str().getBytes("UTF-8"));
    }

    public static void get_bytes_noarg_leak() {
        Sink.sinkBytes(Src.str().getBytes());
    }

    public static void bytes_roundtrip_leak() {
        Sink.sink(new String(Src.str().getBytes()));   // new String(byte[]) constructor transfer
    }

    public static void value_of_chars_leak() {
        Sink.sink(String.valueOf(Src.str().toCharArray()));
    }

    public static void join_leak() {
        Sink.sink(String.join(",", "a", Src.str()));
    }

    public static void string_builder_ctor_leak() {
        Sink.sink(new StringBuilder(Src.str()).toString());
    }

    public static void string_copy_ctor_leak() {
        Sink.sink(new String(Src.str()));
    }

    public static void string_builder_leak() {
        StringBuilder sb = new StringBuilder();
        sb.append("x");
        sb.append(Src.str());
        Sink.sink(sb.toString());
    }

    public static void string_builder_safe() {
        StringBuilder sb = new StringBuilder();
        sb.append("x");
        Sink.sink(sb.toString());
    }

    public static void string_buffer_leak() {
        StringBuffer sb = new StringBuffer();
        sb.append(Src.str());
        Sink.sink(sb.toString());
    }

    /** toString() is taken before the tainted append: no flow at runtime, but flow-insensitive analysis sees one. */
    public static void string_builder_order_fp() {
        StringBuilder sb = new StringBuilder("x");
        String early = sb.toString();
        sb.append(Src.str());
        Sink.sink(early);
    }

    public static void string_builder_chain_leak() {
        Sink.sink(new StringBuilder().append("a").append(Src.str()).append("b").toString());
    }

    public static void fake_sanitizer_leak() {
        Sink.sink(San.fakeClean(Src.str()));   // not registered as sanitizer; trim() on param inside
    }

    public static void run() throws Exception {
        concat_plus_leak(); concat_plus_prefix_leak(); concat_method_leak(); concat_param_miss();
        substring_leak(); trim_leak(); to_upper_leak(); replace_leak(); to_string_leak();
        object_to_string_leak(); value_of_leak(); format_leak(); split_leak();
        to_char_array_leak(); chars_roundtrip_leak(); get_bytes_leak();
        get_bytes_noarg_leak(); bytes_roundtrip_leak(); value_of_chars_leak(); join_leak();
        string_builder_ctor_leak(); string_copy_ctor_leak();
        string_builder_leak(); string_builder_safe(); string_buffer_leak();
        string_builder_order_fp(); string_builder_chain_leak(); fake_sanitizer_leak();
    }
}
