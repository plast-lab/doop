package app;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
@RestController
public class ZoneController {
    @Autowired ZoneRepository zones;
    @GetMapping("/list")
    public int list() {
        ZoneCriteria criteria = new ZoneCriteria();
        // A lambda Specification capturing the criteria (as eladmin's services build them).
        return zones.findAll((root, query, cb) -> QueryHelp.getPredicate(root, criteria, cb)).size();
    }
    @GetMapping("/count")
    public long count() { return zones.count(new CodeSpec(new ZoneCriteria())); }
    public Object unused() { return new UnusedSpec(); }
}
