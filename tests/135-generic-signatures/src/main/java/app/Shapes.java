package app;
import java.util.List;
import java.util.Map;
// Generic shapes for the signature facts: a bounded class type variable, a nested
// wildcard, a generic array, an inner class of a parameterized type and a generic method.
public class Shapes<K extends Comparable<K>> {
    Map<K, List<? extends Number>> index;
    K[] keys;
    Shapes<K>.Inner<String> inner;
    class Inner<V> { V value; }
    static <U extends Comparable<U>> U max(List<? super U> xs, U fallback) { return fallback; }
}
