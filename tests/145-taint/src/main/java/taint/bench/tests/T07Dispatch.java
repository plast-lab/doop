package taint.bench.tests;

import taint.bench.*;
import taint.bench.Readers.*;

/** Virtual dispatch for sources and sinks. */
public class T07Dispatch {

    static boolean flag = System.currentTimeMillis() > 0;

    /** Source on NetReader.read(); the call resolves there. */
    public static void concrete_source_via_interface_leak() {
        Reader r = new NetReader();
        Sink.sink(r.read());
    }

    /** Same interface, but the receiver is SafeReader, which is not a source. CHA would report this. */
    public static void sibling_not_source_safe() {
        Reader r = new SafeReader();
        Sink.sink(r.read());
    }

    public static void either_receiver_leak() {
        Reader r = flag ? new NetReader() : new SafeReader();
        Sink.sink(r.read());
    }

    /** Source declared on the interface method Reader2.read(); the call resolves to NetReader2.read(), reached by override expansion. */
    public static void interface_decl_source_leak() {
        Reader2 r = new NetReader2();
        Sink.sink(r.read());
    }

    /** Source declared by a regex entry matching Reader3.read(). */
    public static void regex_source_leak() {
        Reader3 r = new NetReader3();
        Sink.sink(r.read());
    }

    /** Base.read() is the source; Sub.read() calls super.read(). */
    public static void super_call_leak() {
        Sink.sink(new Sub().read());
    }

    /** Sink registered on ConsoleOut.write; call resolves there. */
    public static void concrete_sink_via_abstract_leak() {
        Out o = new ConsoleOut();
        o.write(Src.str());
    }

    /** Sink registered on AbstractOut.write only; override expansion reaches FileOut.write. */
    public static void abstract_sink_decl_leak() {
        AbstractOut o = new FileOut();
        o.write(Src.str());
    }

    public static void run() {
        concrete_source_via_interface_leak(); sibling_not_source_safe(); either_receiver_leak();
        interface_decl_source_leak(); regex_source_leak(); super_call_leak();
        concrete_sink_via_abstract_leak(); abstract_sink_decl_leak();
    }
}
