package app;
import org.springframework.boot.context.properties.ConfigurationProperties;
// Bean name "shop-app.ShopProperties".
@ConfigurationProperties(prefix = "shop")
public class ShopProperties {
    private String name;
    private java.util.List<Item> items = new java.util.ArrayList<>();
    public String getName() { return name; }
    public void setName(String n) { name = n; }
    // The binder reads the list and binds shop.items[0].sku into new Item objects.
    public java.util.List<Item> getItems() { return items; }
}
