package taint.bench.tests;

import taint.bench.*;

/** Taint carried by exception objects. */
public class T10Exceptions {

    static class TaintedException extends RuntimeException {
        private static final long serialVersionUID = 1L;
        final String payload;
        TaintedException(String payload) { super("msg"); this.payload = payload; }
    }

    public static void exception_message_leak() {
        try {
            throw new RuntimeException(Src.str());
        } catch (RuntimeException e) {
            Sink.sink(e.getMessage());
        }
    }

    public static void exception_field_leak() {
        try {
            throw new TaintedException(Src.str());
        } catch (TaintedException e) {
            Sink.sink(e.payload);
        }
    }

    public static void exception_across_methods_leak() {
        try {
            exception_across_methods_leak__thrower();
        } catch (RuntimeException e) {
            Sink.sink(e.getMessage());
        }
    }
    private static void exception_across_methods_leak__thrower() { throw new RuntimeException(Src.str()); }

    public static void exception_constant_safe() {
        try {
            throw new RuntimeException("constant");
        } catch (RuntimeException e) {
            Sink.sink(e.getMessage());
        }
    }

    public static void finally_leak() {
        String t = Src.str();
        try {
            t.length();
        } finally {
            Sink.sink(t);
        }
    }

    public static void run() {
        exception_message_leak(); exception_field_leak(); exception_across_methods_leak();
        exception_constant_safe(); finally_leak();
    }
}
