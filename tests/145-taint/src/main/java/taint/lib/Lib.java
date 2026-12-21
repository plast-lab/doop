package taint.lib;

import taint.bench.*;

/**
 * LIBRARY code: outside the application scope (--regex 'taint.bench.**'), analyzed like the JDK.
 * Lets the benchmark probe the application/library distinctions of the taint rules without the JDK's noise.
 */
public class Lib {
    public static String callSource() { return Src.str(); }
    public static String callFlaggedSource() { return Src.libStr(); }
    public static void sink(String s) { Sink.sink(s); }
    public static void flaggedSink(String s) { Sink.libSink(s); }
    public static int add(int a, int b) { return a + b; }
    public static String load(Box b) { return b.v; }
    public static Box wrap(String s) { return new Box(s); }
    public static String secretValue(Secret s) { return s.v; }
    public static String concat(String a, String b) { return a + b; }
    public static String roundtrip(String s) { return new String(s.toCharArray()); }
    public static String upper(String s) { return s.toUpperCase().trim(); }
}
