package app;
// The repository-specific implementation (<repository>Impl).
public class ItemRepositoryImpl implements ItemRepositoryCustom {
    static final String PREFIX = System.getProperty("prefix", "p-");

    public Item findSpecial(String key) {
        return new Item();
    }
}
