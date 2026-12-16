package app;
/** Single-parameter constructor without @Inject; qualified field without @Inject; plain @Inject field. */
@jakarta.inject.Singleton
public class Root {
    final Dep dep;
    @jakarta.inject.Named("fast") Svc svc;
    @jakarta.inject.Inject Conn conn;
    Root(Dep dep) { this.dep = dep; }
    void run() { svc.go(); conn.open(); }
}
