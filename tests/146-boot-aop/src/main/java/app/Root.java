package app;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
@Component
public class Root implements CommandLineRunner {
    @Autowired Svc svc;
    Item got;
    public void run(String... args) { got = svc.make(); }
}
