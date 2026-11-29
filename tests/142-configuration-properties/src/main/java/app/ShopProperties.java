package app;
import org.springframework.boot.context.properties.ConfigurationProperties;
// Bean name "shop-app.ShopProperties".
@ConfigurationProperties(prefix = "shop")
public class ShopProperties { private String name; public String getName() { return name; } public void setName(String n) { name = n; } }
