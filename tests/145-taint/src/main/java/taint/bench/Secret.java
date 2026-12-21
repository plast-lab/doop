package taint.bench;

/** A value type whose no-argument instance method leak() is registered as a sink (sink on the receiver). */
public class Secret {
    public String v;
    public Secret(String v) { this.v = v; }
    public void leak() { }
}
