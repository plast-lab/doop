package app;
// Serialized as the controller's response: Jackson writes its own properties
// and the ones it inherits (total). It overrides getSize, so Paged.getSize is
// never called on it.
public class ItemPage extends Paged {
    private String first;
    public String getFirst() { return first; }
    @Override public int getSize() { return 1; }
}
