package taint.bench.tests;

import taint.bench.*;
import taint.bench.Readers.Callback;

/** Interprocedural flow and the effect of context sensitivity. */
public class T06Interproc {

    private static String id(String s) { return s; }
    private static void param_leak__passToSink(String s) { Sink.sink(s); }
    private static String chainA(String s) { return chainB(s); }
    private static String chainB(String s) { return chainC(s); }
    private static String chainC(String s) { return s; }
    private static String recurse(String s, int n) { return n == 0 ? s : recurse(s, n - 1); }
    private static Box make(String s) { return new Box(s); }

    public static void return_leak() {
        Sink.sink(id(Src.str()));
    }

    public static void param_leak() {
        param_leak__passToSink(Src.str());
    }

    /** id() is called with taint elsewhere; here it gets a constant. Needs call-site sensitivity. */
    public static void identity_separate_calls_fp() {
        id(Src.str());
        Sink.sink(id("constant"));
    }

    public static void deep_chain_leak() {
        Sink.sink(chainA(Src.str()));
    }

    public static void recursion_leak() {
        Sink.sink(recurse(Src.str(), 3));
    }

    /** Same factory allocation site for both boxes. Needs call-site-sensitive heap contexts. */
    public static void factory_same_site_fp() {
        Box tainted = make(Src.str());
        Box clean = make("constant");
        Sink.sink(clean.v);
    }

    /** Container allocates its storage internally; two containers share that allocation site. Needs object sensitivity. */
    static class Container {
        private final Box store = new Box();
        void put(String s) { store.v = s; }
        String get() { return store.v; }
    }

    public static void inner_allocation_fp() {
        Container c1 = new Container();
        Container c2 = new Container();
        c1.put(Src.str());
        c2.put("constant");
        Sink.sink(c2.get());
    }

    public static void inner_allocation_leak() {
        Container c = new Container();
        c.put(Src.str());
        Sink.sink(c.get());
    }

    public static void callback_leak() {
        Callback cb = new Callback() { public void call(String s) { Sink.sink(s); } };
        cb.call(Src.str());
    }

    public static void callback_safe() {
        Callback cb = new Callback() { public void call(String s) { Sink.sink("constant"); } };
        cb.call(Src.str());
    }

    public static void run() {
        return_leak(); param_leak(); identity_separate_calls_fp(); deep_chain_leak(); recursion_leak();
        factory_same_site_fp(); inner_allocation_fp(); inner_allocation_leak(); callback_leak(); callback_safe();
    }
}
