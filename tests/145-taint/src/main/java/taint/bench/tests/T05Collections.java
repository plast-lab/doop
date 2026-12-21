package taint.bench.tests;

import taint.bench.*;
import java.util.*;

/** Taint through JDK collections (analyzed as library code) plus the explicit Iterator/Map transfer rules. */
public class T05Collections {

    public static void list_leak() {
        List<String> list = new ArrayList<String>();
        list.add(Src.str());
        Sink.sink(list.get(0));
    }

    /** Two lists; only one holds taint. Context-insensitive analysis merges their backing arrays. */
    public static void list_separate_fp() {
        List<String> l1 = new ArrayList<String>();
        List<String> l2 = new ArrayList<String>();
        l1.add(Src.str());
        l2.add("constant");
        Sink.sink(l2.get(0));
    }

    public static void linked_list_leak() {
        LinkedList<String> list = new LinkedList<String>();
        list.add(Src.str());
        Sink.sink(list.get(0));
    }

    public static void map_value_leak() {
        Map<String, String> map = new HashMap<String, String>();
        map.put("k", Src.str());
        Sink.sink(map.get("k"));
    }

    /** Taint goes into the key, the sink reads a value. Under a context-insensitive heap HashMap$Node is one object program-wide. */
    public static void map_key_fp() {
        Map<String, String> map = new HashMap<String, String>();
        map.put(Src.str(), "constant");
        Sink.sink(map.get("x"));
    }

    public static void map_entry_leak() {
        Map<String, String> map = new HashMap<String, String>();
        map.put("k", Src.str());
        for (Map.Entry<String, String> e : map.entrySet()) Sink.sink(e.getValue());
    }

    public static void iterator_leak() {
        List<String> list = new ArrayList<String>();
        list.add(Src.str());
        for (String s : list) Sink.sink(s);
    }

    public static void set_leak() {
        Set<String> set = new HashSet<String>();
        set.add(Src.str());
        for (String s : set) Sink.sink(s);
    }

    /** The idiom toArray(new T[0]): the empty array takes no stores and the copyOf branch yields an Object[]. */
    public static void to_array_empty_miss() {
        List<String> list = new ArrayList<String>();
        list.add(Src.str());
        Sink.sink(list.toArray(new String[0])[0]);
    }

    public static void to_array_sized_leak() {
        List<String> list = new ArrayList<String>();
        list.add(Src.str());
        Sink.sink(list.toArray(new String[list.size()])[0]);
    }

    public static void arrays_as_list_leak() {
        List<String> list = Arrays.asList(Src.str());
        Sink.sink(list.get(0));
    }

    public static void collections_unmodifiable_leak() {
        List<String> list = new ArrayList<String>();
        list.add(Src.str());
        Sink.sink(Collections.unmodifiableList(list).get(0));
    }

    public static void run() {
        list_leak(); list_separate_fp(); linked_list_leak(); map_value_leak(); map_key_fp();
        map_entry_leak(); iterator_leak(); set_leak(); to_array_empty_miss(); to_array_sized_leak(); arrays_as_list_leak();
        collections_unmodifiable_leak();
    }
}
