package app;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
@Component
public class OrderService implements Orders {
    @Transactional public void place() { }
}
