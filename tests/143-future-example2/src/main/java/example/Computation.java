package example;

public class Computation {
    private final int base;

    public Computation(int base) { this.base = base; }

    public Integer computation() {
        return base * 2;
    }
}
