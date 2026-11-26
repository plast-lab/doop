package app;
// Test 131: the paging properties of every list response, declared once.
public abstract class Paged {
    private int total;
    private int size;
    public int getTotal() { return total; }
    public void setTotal(int total) { this.total = total; }
    public int getSize() { return size; }
}
