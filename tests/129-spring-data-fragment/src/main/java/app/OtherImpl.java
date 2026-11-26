package app;
// Implements the fragment but is not named for it: not a delegate.
public class OtherImpl implements ItemRepositoryCustom {
    public Item findSpecial(String key) { return new Item(); }
}
