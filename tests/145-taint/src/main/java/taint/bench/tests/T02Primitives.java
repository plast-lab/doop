package taint.bench.tests;

import taint.bench.*;

/** Taint on primitive values. Arithmetic is modeled only under --enable-model-primitives, and only in application code. */
public class T02Primitives {

    public static void int_direct_leak() {
        int n = Src.num();
        Sink.sinkInt(n);
    }

    public static void int_arith_miss() {
        int n = Src.num() + 1;
        Sink.sinkInt(n);
    }

    public static void int_boxing_leak() {
        Integer b = Src.num();          // Integer.valueOf(int): the boxing summary
        Sink.sinkObj(b);
    }

    public static void parse_int_leak() {
        Sink.sinkInt(Integer.parseInt(Src.str()));
    }

    public static void string_length_miss() {
        Sink.sinkInt(Src.str().length());
    }

    public static void char_at_leak() {
        char c = Src.str().charAt(0);   // String.charAt is a registered BaseToRet transfer
        Sink.sinkInt(c);
    }

    public static void long_cast_leak() {
        long l = (long) Src.num();      // cast to a primitive type re-mints the taint in the target type
        Sink.sinkInt((int) l);
    }

    public static void int_param_leak() {
        int_param_leak__passInt(Src.num());
    }
    private static void int_param_leak__passInt(int i) { Sink.sinkInt(i); }

    public static void int_array_leak() {
        int[] a = new int[1];
        a[0] = Src.num();
        Sink.sinkInt(a[0]);
    }

    public static void int_field_leak() {
        Box b = new Box();
        b.n = Src.num();
        Sink.sinkInt(b.n);
    }

    public static void int_unboxing_leak() {
        Integer b = Integer.valueOf(Src.num());   // the int mock is stored in Integer.value inside the JDK
        Sink.sinkInt(b.intValue());
    }

    public static void run() {
        int_direct_leak(); int_arith_miss(); int_boxing_leak(); parse_int_leak();
        string_length_miss(); char_at_leak();
        long_cast_leak(); int_param_leak(); int_array_leak(); int_field_leak(); int_unboxing_leak();
    }
}
