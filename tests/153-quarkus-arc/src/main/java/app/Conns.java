package app;
/** No bean-defining annotation: ArC still makes it a bean because it declares a producer. */
public class Conns {
    @jakarta.enterprise.inject.Produces Conn conn() { return new Conn(); }
}
