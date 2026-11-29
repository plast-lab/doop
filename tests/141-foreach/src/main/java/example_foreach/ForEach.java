package example_foreach;

import java.util.Arrays;
import java.util.List;

// Iterable.forEach() with a lambda (an invokedynamic call site).
public class ForEach {
    private final List<String> list = Arrays.asList("a", "b", "c");

    public void printTheList() {
        list.forEach(s -> System.out.println(s));
    }

    public static void main(String[] args) {
        new ForEach().printTheList();
    }
}
