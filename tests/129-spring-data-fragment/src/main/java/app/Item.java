package app;
import javax.persistence.Entity;

@Entity
public class Item {
    public String name() { return "item"; }
    public String label() { return "label"; }
    public int weight() { return 1; }
}
