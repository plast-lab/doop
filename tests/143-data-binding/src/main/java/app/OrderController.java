package app;
import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
// Jackson reads the request bodies and writes the responses: no application code calls
// the accessors of Order, Line, Receipt, Customer or Summary.
@RestController
public class OrderController {
    // Order: @JsonCreator constructor taking List<Line>; Lines: no-arg constructor + setters.
    @PostMapping("/orders")
    public Receipt place(@RequestBody Order order) { return new Receipt(order.size()); }
    // The body of a ResponseEntity<List<Summary>>: Summary's getters.
    @GetMapping("/orders")
    public ResponseEntity<List<Summary>> list(@RequestParam("q") String q) {
        return ResponseEntity.ok(Collections.singletonList(new Summary(q)));
    }
    // An unannotated application-class parameter is a @ModelAttribute: WebDataBinder creates
    // the SearchForm and its nested Page and calls their setters.
    @GetMapping("/search")
    public String search(SearchForm form) { return "ok"; }
    // A JAXBContext for Catalog: JAXB (un)marshals Catalogs and their Entries.
    @GetMapping("/catalog")
    public String catalog() { jakarta.xml.bind.JAXBContext.newInstance(Catalog.class); return "ok"; }
}
