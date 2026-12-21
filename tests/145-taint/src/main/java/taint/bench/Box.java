package taint.bench;

import java.io.Serializable;

public class Box implements Serializable {
    private static final long serialVersionUID = 1L;
    public String v;
    public transient String t;
    public Box inner;
    public int n;

    public Box() { }
    public Box(String v) { this.v = v; }
    public String get() { return v; }
    public void set(String s) { v = s; }
}
