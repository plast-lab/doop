package taint.bench.tests;

import taint.bench.*;

/** Taint through fields, arrays and static state. */
public class T04Heap {

    static String staticF;
    static String staticG;

    public static void field_leak() {
        Box b = new Box();
        b.v = Src.str();
        Sink.sink(b.v);
    }

    public static void field_other_object_safe() {
        Box b1 = new Box();
        Box b2 = new Box();
        b1.v = Src.str();
        b2.v = "constant";
        Sink.sink(b2.v);
    }

    /** Both boxes come from the same allocation site: allocation-site abstraction merges them. */
    public static void field_same_site_fp() {
        Box[] boxes = new Box[2];
        for (int i = 0; i < 2; i++) boxes[i] = new Box();
        boxes[0].v = Src.str();
        boxes[1].v = "constant";
        Sink.sink(boxes[1].v);
    }

    public static void alias_leak() {
        Box b1 = new Box();
        Box b2 = b1;
        b2.v = Src.str();
        Sink.sink(b1.v);
    }

    /** The field is overwritten with a constant before the sink: needs a strong update to see it. */
    public static void field_overwrite_fp() {
        Box b = new Box();
        b.v = Src.str();
        b.v = "constant";
        Sink.sink(b.v);
    }

    public static void nested_field_leak() {
        Box outer = new Box();
        outer.inner = new Box();
        outer.inner.v = Src.str();
        Sink.sink(outer.inner.v);
    }

    public static void static_field_leak() {
        staticF = Src.str();
        Sink.sink(staticF);
    }

    /** The static field is read before it is ever written with taint. */
    public static void static_field_order_fp() {
        Sink.sink(staticG);
        staticG = Src.str();
    }

    public static void array_leak() {
        String[] arr = new String[2];
        arr[0] = Src.str();
        Sink.sink(arr[0]);
    }

    /** Array elements are not distinguished by index. */
    public static void array_index_fp() {
        String[] arr = new String[2];
        arr[0] = Src.str();
        arr[1] = "constant";
        Sink.sink(arr[1]);
    }

    public static void array_source_leak() {
        String[] arr = Src.strs();
        Sink.sink(arr[0]);
    }

    public static void array_copy_leak() {
        String[] src = new String[] { Src.str() };
        String[] dst = new String[1];
        System.arraycopy(src, 0, dst, 0, 1);
        Sink.sink(dst[0]);
    }

    public static void constructor_store_leak() {
        Box b = new Box(Src.str());
        Sink.sink(b.get());
    }

    public static void setter_getter_leak() {
        Box b = new Box();
        b.set(Src.str());
        Sink.sink(b.get());
    }

    public static void run() {
        field_leak(); field_other_object_safe(); field_same_site_fp(); alias_leak();
        field_overwrite_fp(); nested_field_leak(); static_field_leak(); static_field_order_fp();
        array_leak(); array_index_fp(); array_source_leak(); array_copy_leak();
        constructor_store_leak(); setter_getter_leak();
    }
}
