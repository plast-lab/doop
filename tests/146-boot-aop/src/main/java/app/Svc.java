package app;
import org.springframework.stereotype.Component;
@Component
public class Svc {
    @Mark public Item make() { return new Item(); }
}
