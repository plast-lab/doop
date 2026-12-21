package taint.bench.tests;

import taint.bench.*;

/** Implicit (control-dependent) flows. P/Taint tracks explicit flows only; these are expected misses. */
public class T12Implicit {

    public static void branch_miss() {
        if (Src.str().equals("a")) Sink.sink("yes"); else Sink.sink("no");
    }

    public static void loop_count_miss() {
        int n = 0;
        for (char c : Src.str().toCharArray()) if (c == 'a') n++;
        Sink.sinkInt(n);
    }

    public static void copy_by_branches_miss() {
        String t = Src.str();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            if (t.charAt(i) == 'a') sb.append('a'); else sb.append('b');
        }
        Sink.sink(sb.toString());
    }

    public static void run() {
        branch_miss(); loop_count_miss(); copy_by_branches_miss();
    }
}
