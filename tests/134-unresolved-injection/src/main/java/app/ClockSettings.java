package app;

import org.springframework.beans.factory.annotation.Autowired;

// Not a bean: no stereotype, no @Bean method returns it, nothing the container
// creates extends it. Its @Autowired field is never injected, so it is not an
// unresolved injection point of the application.
public class ClockSettings {
    @Autowired private Clock clock;
}
