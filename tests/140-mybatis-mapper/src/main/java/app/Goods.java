package app;
public class Goods {
    private long id;
    private String name;
    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getName() { return name; }
    // Read only by insertBatch's XML.
    public int getPrice() { return 1; }
    public void setName(String name) { this.name = name; }
    public enum Column {
        name("name");
        private final String column;
        Column(String column) { this.column = column; }
        public String getEscapedColumnName() { return "`" + column + "`"; }
        // Not read by the XML.
        public String getJavaProperty() { return column; }
    }
}
