package taint.bench.tests;

import taint.bench.*;

/** The positional spec kinds of the taint addon beyond return sources and actual-parameter sinks. */
public class T14SpecKinds {

    // ---- TaintSourceFormalParam: the formal is tainted whatever the caller passes ----
    static String formal_param_source_leak__entry(String req) { return req; }              // index 0 registered
    static String formal_param_source_other_index_safe__entry2(String a, String b) { return a; }   // index 1 registered
    static int formal_param_source_primitive_miss__entryInt(int n) { return n; }   // index 0 registered; primitive

    public static void formal_param_source_leak() {
        Sink.sink(formal_param_source_leak__entry("constant"));
    }

    public static void formal_param_source_other_index_safe() {
        Sink.sink(formal_param_source_other_index_safe__entry2("constant", "constant"));
    }

    /** Helpers that carry a source or sink are named <test>__<helper>, so that the checks (addons/testing/TestTaint.dl) attribute them to the test.
     *  Formal-parameter sources are reference-typed only (isReferenceType in the rule). */
    public static void formal_param_source_primitive_miss() {
        Sink.sinkInt(formal_param_source_primitive_miss__entryInt(1));
    }

    // ---- TaintSourceActualParam index 0 on Src.fill(byte[]) ----
    public static void actual_param_source_leak() {
        byte[] b = new byte[4];
        Src.fill(b);
        Sink.sinkBytes(b);
    }

    public static void actual_param_source_other_safe() {
        byte[] b = new byte[4];
        byte[] c = new byte[4];
        Src.fill(b);
        Sink.sinkBytes(c);
    }

    // ---- TaintSourceBase on Src$Conn.<init>() and Src$Loader.load() ----
    public static void base_source_ctor_leak() {
        Src.Conn c = new Src.Conn();
        Sink.sinkObj(c);
    }

    /** Deep taint: a field loaded off the tainted object, in application code. */
    public static void base_source_ctor_field_leak() {
        Sink.sink(new Src.Conn().host);
    }

    public static void base_source_method_leak() {
        Src.Loader l = new Src.Loader();
        l.load();
        Sink.sinkObj(l);
    }

    /** The receiver is sunk BEFORE the call that taints it; flow-insensitive analysis reports it. */
    public static void base_source_method_order_fp() {
        Src.Loader l = new Src.Loader();
        Sink.sinkObj(l);
        l.load();
    }

    // ---- TaintSourceThis on Src$Req.self() ----
    public static void this_source_leak() {
        Sink.sinkObj(new Src.Req().self());
    }

    public static void this_source_field_leak() {
        Sink.sink(new Src.Req().self().id);
    }

    // ---- TaintSourceField on Src$Config.secret (static) and Src$Config.name (instance) ----
    public static void static_field_source_leak() {
        Sink.sink(Src.Config.secret);
    }

    public static void instance_field_source_leak() {
        Sink.sink(new Src.Config().name);
    }

    public static void field_source_sibling_safe() {
        Sink.sink(new Src.Config().other);
    }

    // ---- TaintSourceType on Src$Token ----
    public static void type_source_leak() {
        Sink.sinkObj(new Src.Token());
    }

    public static void type_source_subtype_leak() {
        Sink.sinkObj(new Src.SubToken());
    }

    public static void type_source_field_leak() {
        Sink.sink(new Src.Token().v);
    }

    /** Entry-position mock: a formal declared as the type is tainted even when the actual is null. */
    static Src.Token type_source_formal_mock_leak__passToken(Src.Token t) { return t; }
    public static void type_source_formal_mock_leak() {
        Sink.sinkObj(type_source_formal_mock_leak__passToken(null));
    }

    public static void type_source_unrelated_safe() {
        Sink.sinkObj(new Box());
    }

    // ---- TaintSinkReturn on these two methods ----
    public static String return_sink_leak() {
        return Src.str();
    }

    public static String return_sink_safe() {
        return "constant";
    }

    // ---- TaintSinkField on Sink$Sess.last (static) and Sink$Sess.lastInst (instance) ----
    public static void field_sink_static_leak() {
        Sink.Sess.last = Src.str();
    }

    public static void field_sink_static_safe() {
        Sink.Sess.last = "constant";
    }

    public static void field_sink_instance_leak() {
        new Sink.Sess().lastInst = Src.str();
    }

    // ---- TaintSinkAnyActualParam on Sink.log(String, String) ----
    public static void any_param_sink_leak() {
        Sink.log("constant", Src.str());
    }

    public static void any_param_sink_first_leak() {
        Sink.log(Src.str(), "constant");
    }

    public static void run() {
        formal_param_source_leak(); formal_param_source_other_index_safe(); formal_param_source_primitive_miss();
        actual_param_source_leak(); actual_param_source_other_safe();
        base_source_ctor_leak(); base_source_ctor_field_leak(); base_source_method_leak(); base_source_method_order_fp();
        this_source_leak(); this_source_field_leak();
        static_field_source_leak(); instance_field_source_leak(); field_source_sibling_safe();
        type_source_leak(); type_source_subtype_leak(); type_source_field_leak(); type_source_formal_mock_leak();
        type_source_unrelated_safe();
        return_sink_leak(); return_sink_safe();
        field_sink_static_leak(); field_sink_static_safe(); field_sink_instance_leak();
        any_param_sink_leak(); any_param_sink_first_leak();
    }
}
