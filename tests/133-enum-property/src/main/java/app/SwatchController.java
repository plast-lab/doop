package app;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SwatchController {
    @GetMapping("/swatch")
    public Swatch swatch() { return new Swatch(); }
}
