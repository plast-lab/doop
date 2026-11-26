package app;
// The fragment's implementation (<fragment>Impl). It has no stereotype
// annotation: Spring Data creates it as a bean itself, constructor included.
public class StampFragmentImpl implements StampFragment {
    public StampFragmentImpl() {
        Audit.record();
    }

    public String stamp(Item item) { return "stamped"; }
}
