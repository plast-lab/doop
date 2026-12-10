package app;
// Not serialized itself; Swatch inherits its property (Jackson detects it through the public
// getter: a private field alone is not visible to Jackson's default visibility).
public abstract class Painted {
    private Color color;
    public Color getColor() { return color; }
}
