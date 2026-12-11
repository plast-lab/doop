package app;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
@Component
public class Client implements InitializingBean {
    @Autowired Catalog catalog;
    @Autowired Prices prices;
    public void afterPropertiesSet() { catalog.find("a"); prices.price("b"); }
}
