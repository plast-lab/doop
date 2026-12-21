package taint.bench.tests;

import taint.bench.*;

/** Basic source-to-sink plumbing. One sink call per method. */
public class T01Basic {

    public static void direct_leak() {
        Sink.sink(Src.str());
    }

    public static void local_copy_leak() {
        String s = Src.str();
        String t = s;
        Sink.sink(t);
    }

    public static void unused_source_safe() {
        Src.str();
        Sink.sink("constant");
    }

    public static void constant_safe() {
        Sink.sink("constant");
    }

    public static void object_source_leak() {
        Object o = Src.obj();
        Sink.sinkObj(o);
    }

    public static void upcast_leak() {
        Object o = Src.str();
        Sink.sinkObj(o);
    }

    public static void downcast_leak() {
        Object o = Src.obj();
        String s = (String) o;
        Sink.sink(s);
    }

    public static void wrong_arg_index_safe() {
        Sink.sinkArg1(Src.str(), "constant");
    }

    public static void right_arg_index_leak() {
        Sink.sinkArg1("constant", Src.str());
    }

    /** Sink registered on the receiver of a no-argument method. */
    public static void receiver_sink_leak() {
        Src.secret().leak();
    }

    public static void receiver_sink_safe() {
        new Secret("constant").leak();
    }

    public static void instance_source_leak() {
        Sink.sink(new Src().istr());
    }

    /** Source called inside a non-sensitive helper, result passed on. */
    public static void source_in_helper_leak() {
        Sink.sink(source_in_helper_leak__fetch());
    }
    private static String source_in_helper_leak__fetch() { return Src.str(); }

    /** This method is never called from Main: whole-program analysis must not report it. */
    public static void dead_code_safe() {
        Sink.sink(Src.str());
    }

    public static void run() {
        direct_leak(); local_copy_leak(); unused_source_safe(); constant_safe();
        object_source_leak(); upcast_leak(); downcast_leak();
        wrong_arg_index_safe(); right_arg_index_leak();
        receiver_sink_leak(); receiver_sink_safe(); instance_source_leak(); source_in_helper_leak();
    }
}
