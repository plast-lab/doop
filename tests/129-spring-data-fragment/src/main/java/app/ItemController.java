package app;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ItemController {
    @Autowired
    ItemRepository items;

    @GetMapping("/item")
    public String item(String key) {
        Item i = items.findSpecial(key);
        return i.name();
    }
}
