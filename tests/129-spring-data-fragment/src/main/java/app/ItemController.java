package app;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ItemController {
    @Autowired
    ItemRepository items;

    // A fragment method: runs ItemRepositoryImpl.findSpecial.
    @GetMapping("/item")
    public String item(String key) {
        Item i = items.findSpecial(key);
        return i.name();
    }

    // A second fragment's method: runs StampFragmentImpl.stamp.
    @GetMapping("/stamp")
    public String stamp(String key) {
        return items.stamp(items.findSpecial(key));
    }

    // Query methods: the proxy returns Items.
    @GetMapping("/label")
    public String label(String name) {
        return items.findByName(name).label();
    }

    // The elements reach a lambda through a stream, with no cast in the
    // application's code; the lambda captures `this`.
    @GetMapping("/weight")
    public int weight(String kind) {
        return items.findByKind(kind).stream().mapToInt(i -> weigh(i)).sum();
    }

    private int weigh(Item i) { return i.weight(); }
}
