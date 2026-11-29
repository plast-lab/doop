package app;
public class Goods {
    private String name;
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public enum Column {
        name("name");
        private final String column;
        Column(String column) { this.column = column; }
        public String getEscapedColumnName() { return "`" + column + "`"; }
    }
}
