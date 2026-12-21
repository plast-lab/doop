package taint.bench.tests;

import taint.bench.*;
import java.lang.reflect.Method;

/** Threads and reflection. Reflective edges (ReflectiveCallGraphEdge) are not part of CallGraphEdge, which the taint rules read. */
public class T13Dynamic {

    public static void thread_leak() throws Exception {
        final String t = Src.str();
        Thread th = new Thread(new Runnable() { public void run() { Sink.sink(t); } });
        th.start();
        th.join();
    }

    public static void thread_lambda_leak() throws Exception {
        final String t = Src.str();
        Thread th = new Thread(() -> Sink.sink(t));
        th.start();
        th.join();
    }

    public static void reflective_sink_call_miss() throws Exception {
        Method m = Sink.class.getMethod("sink", String.class);
        m.invoke(null, Src.str());
    }

    public static void reflective_source_call_miss() throws Exception {
        Method m = Src.class.getMethod("str");
        Sink.sink((String) m.invoke(null));
    }

    public static void run() throws Exception {
        thread_leak(); thread_lambda_leak(); reflective_sink_call_miss(); reflective_source_call_miss();
    }
}
