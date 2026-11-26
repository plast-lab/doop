package app;
// Found by name (<repository>Impl) and created as a bean, though no call is
// delegated to it.
public class LooseRepositoryImpl {
    public LooseRepositoryImpl() {
        Audit.loose();
    }
}
