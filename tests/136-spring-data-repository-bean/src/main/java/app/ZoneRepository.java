package app;
public interface ZoneRepository extends BaseRepository<Zone> {
    // A default method: it runs on the repository's proxy.
    default String firstCode() { return findByCode("first").code(); }
}
