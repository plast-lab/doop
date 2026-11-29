package app;
// Not a criterion: it shares the names of Criterion's and Goods's properties, and
// only sits in a list, so nothing reads them.
public class Note {
    public String getCondition() { return "note"; }
    public boolean isNoValue() { return true; }
    public boolean isSingleValue() { return false; }
    public Object getValue() { return null; }
    public int getPrice() { return 0; }
}
