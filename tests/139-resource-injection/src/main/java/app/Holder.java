package app;
import javax.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
// Two Repo beans (firstRepo, special) and one Greeter bean (greeterImpl).
@RestController
public class Holder {
    @Resource Repo firstRepo;               // by name: the default id of FirstRepo
    @Resource Repo special;                 // by name: the explicit id of SecondRepo
    @Resource(name = "firstRepo") Repo any; // by the explicit name
    @Resource Greeter greeter;              // no bean named greeter: by type, GreeterImpl
    @Resource(name = "missing") Greeter g;  // explicit name of no bean: unresolved, no type fallback
    Repo viaSetter;
    Greeter greeterViaSetter;
    @Resource public void setSpecial(Repo r) { viaSetter = r; }            // property special: SecondRepo
    @Resource public void setGreeting(Greeter x) { greeterViaSetter = x; } // no bean greeting: by type
    @GetMapping
    public Object all() { return firstRepo.find() + special.find() + any.find() + greeter.greet() + g + viaSetter + greeterViaSetter; }
}
