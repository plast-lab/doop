package taint.bench.tests;

import taint.bench.*;
import java.util.*;
import java.util.function.*;

/** invokedynamic: lambdas, method references, streams. */
public class T09Lambdas {

    public static void lambda_supplier_leak() {
        Supplier<String> s = () -> Src.str();
        Sink.sink(s.get());
    }

    public static void lambda_supplier_safe() {
        Supplier<String> s = () -> "constant";
        Sink.sink(s.get());
    }

    public static void lambda_capture_leak() {
        String t = Src.str();
        Runnable r = () -> Sink.sink(t);
        r.run();
    }

    /** The method reference is invoked through LambdaCallGraphEdge, which the taint rules do not read. */
    public static void method_ref_miss() {
        Supplier<String> s = Src::str;
        Sink.sink(s.get());
    }

    public static void lambda_function_leak() {
        Function<String, String> f = x -> x;
        Sink.sink(f.apply(Src.str()));
    }

    public static void lambda_function_transform_leak() {
        Function<String, String> f = x -> x + "!";
        Sink.sink(f.apply(Src.str()));
    }

    public static void foreach_lambda_leak() {
        List<String> list = new ArrayList<String>();
        list.add(Src.str());
        list.forEach(s -> Sink.sink(s));
    }

    /** Sink::sink is invoked inside ArrayList.forEach through LambdaCallGraphEdge: the sink site is never matched. */
    public static void foreach_method_ref_miss() {
        List<String> list = new ArrayList<String>();
        list.add(Src.str());
        list.forEach(Sink::sink);
    }

    public static void stream_map_leak() {
        List<String> list = new ArrayList<String>();
        list.add(Src.str());
        list.stream().map(x -> x.trim()).forEach(s -> Sink.sink(s));   // a lambda, not a method reference (see foreach_method_ref_miss)
    }

    public static void optional_leak() {
        Optional<String> o = Optional.of(Src.str());
        Sink.sink(o.get());
    }

    public static void run() {
        lambda_supplier_leak(); lambda_supplier_safe(); lambda_capture_leak(); method_ref_miss();
        lambda_function_leak(); lambda_function_transform_leak(); foreach_lambda_leak();
        foreach_method_ref_miss(); stream_map_leak(); optional_leak();
    }
}
