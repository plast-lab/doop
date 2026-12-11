package app;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
@Component
public class Client implements InitializingBean {
    @Autowired Mailer mailer;
    @Autowired Reports reports;
    public void afterPropertiesSet() { mailer.send("hi"); reports.build(); }
}
