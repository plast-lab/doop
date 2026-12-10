package app;
import org.example.auto.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
@Component
public class Consumer {
    @Autowired Mapper mapper;
    @Autowired Clock clock;
    @Autowired(required = false) Feature feature;
    @Autowired Greeter greeter;
    @Autowired(required = false) Other other;
    @Autowired YamlThing yamlThing;
    @Autowired Nested nested;
    @Autowired Selected selected;
    @Autowired(required = false) WebThing webThing;
}
