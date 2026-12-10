package app;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
@Component
public class Client implements InitializingBean {
    @Autowired Orders orders;
    public void afterPropertiesSet() { orders.place(); }
}
