package app;
/** Nothing injects it; @Startup makes ArC create it eagerly. */
@io.quarkus.runtime.Startup @jakarta.inject.Singleton
public class Starter { @jakarta.inject.Inject Dep dep; }
