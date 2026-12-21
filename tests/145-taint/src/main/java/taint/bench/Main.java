package taint.bench;

import taint.bench.tests.*;

public class Main {
    public static void main(String[] args) throws Exception {
        T01Basic.run();
        T02Primitives.run();
        T03Strings.run();
        T04Heap.run();
        T05Collections.run();
        T06Interproc.run();
        T07Dispatch.run();
        T08Sanitizers.run();
        T09Lambdas.run();
        T10Exceptions.run();
        T11Serialization.run();
        T12Implicit.run();
        T13Dynamic.run();
        T14SpecKinds.run();
        T15Scope.run();
        T16Precision.run();
        T17Builders.run();
    }
}
