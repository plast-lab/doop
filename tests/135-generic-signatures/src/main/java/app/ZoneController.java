package app;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
@RestController
public class ZoneController {
    @Autowired ZoneRepository zones;
    @GetMapping
    public String zone(String code) { return zones.findByCode(code).code(); }
}
