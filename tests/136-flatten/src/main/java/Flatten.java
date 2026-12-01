import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// flatten() is only called reflectively, with the class and method named by
// string constants: it is reachable only if classic reflection resolves them.
public class Flatten {
    private final List<List<Integer>> nested = new ArrayList<>();
    private final List<Integer> flat = new ArrayList<>();

    public Flatten() {
        nested.add(Arrays.asList(1, 2));
        nested.add(Arrays.asList(3));
    }

    public void flatten() {
        for (List<Integer> l : nested)
            flat.addAll(l);
        System.out.println(flat);
    }

    public static void main(String[] args) throws Exception {
        Class<?> c = Class.forName("Flatten");
        Object o = c.getDeclaredConstructor().newInstance();
        Method m = c.getMethod("flatten");
        m.invoke(o);
    }
}
