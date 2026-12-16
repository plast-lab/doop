package app;
@io.quarkus.runtime.annotations.QuarkusMain
public class Main implements io.quarkus.runtime.QuarkusApplication {
    @jakarta.inject.Inject Root root;
    public int run(String... args) { root.run(); return 0; }
}
