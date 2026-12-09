package app;
// Nothing binds it: its accessors stay unreachable.
public class Unbound { private String x; public void setX(String v) { x = v; } public String getX() { return x; } }
