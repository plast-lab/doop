package app;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
// No interface: a class proxy.
@Component @Async
public class Reports {
    public void build() { }
}
