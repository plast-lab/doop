package app;
import org.springframework.stereotype.Component;
@Component
public class ServiceImpl implements Service {
    @Mark public Tag make(Tag t) { return t; }
    // A call on itself: it does not go through the proxy, so no advice runs for it.
    public Tag viaSelf() { return make(new Tag("self")); }
}
