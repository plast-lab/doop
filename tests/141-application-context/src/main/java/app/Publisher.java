package app;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
// A bean that is also an ApplicationEventPublisher, with bean name "publisher".
@Component
public class Publisher implements ApplicationEventPublisher { public void publishEvent(Object event) { } }
