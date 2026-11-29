package app;
import app.other.OtherProperties;
import app.props.MailProperties;
import javax.annotation.Resource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
@RestController
public class Holder {
    @Autowired ShopProperties shop;
    @Autowired PlainProperties plain;
    @Autowired MailProperties mail;
    @Autowired ProdProperties prod;     // no bean
    @Autowired OtherProperties other;   // no bean
    @Resource(name = "shop-app.ShopProperties") Object byName;
    @GetMapping
    public Object show() { return shop.getName() + plain + mail + prod + other + byName; }
}
