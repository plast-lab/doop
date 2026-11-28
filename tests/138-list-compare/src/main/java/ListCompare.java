import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

// An anonymous Comparator (ListCompare$1) passed to Collections.sort(): its
// compare(Integer, Integer) is reached through the bridge method
// compare(Object, Object) that the library's sort calls.
public class ListCompare {
    public static void main(String[] args) {
        List<Integer> list = new ArrayList<>();
        list.add(3);
        list.add(1);
        list.add(2);
        Collections.sort(list, new Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                return a - b;
            }
        });
        System.out.println(list);
    }
}
