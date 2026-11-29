// A call through an interface's default method: greet() is inherited from
// Greeter and calls the abstract meh(), which Foo implements, so Foo.meh() is
// reachable only if dispatch through the default method is resolved.
interface Greeter {
    default void greet() { meh(); }
    void meh();
}

class Foo implements Greeter {
    public void meh() { System.out.println("meh"); }
}

public class Main {
    public static void main(String[] args) {
        Greeter g = new Foo();
        g.greet();
    }
}
