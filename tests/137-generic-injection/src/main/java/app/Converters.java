package app;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.repository.CrudRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
// Each field's bean is chosen by its type arguments alone (no field is named after its bean).
@RestController
public class Converters {
    @Autowired Mapper<A, RA> first;
    @Autowired Mapper<C, RC> second;
    @Autowired Mapper<B, ? extends Object> third;
    @Autowired CrudRepository<Zone, Long> fourth;
    @GetMapping
    public Object all() { return first.convert(new A()) + "" + second.convert(new C()) + third.convert(new B()) + fourth; }
}
