package app;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
@Component
public class Client implements InitializingBean {
    @Autowired Service service;
    // The proxy is no ServiceImpl: Spring has no bean of that type for this field.
    @Autowired(required = false) ServiceImpl impl;
    public void afterPropertiesSet() {
        service.make(new Tag("proxy"));
        service.viaSelf();
    }
}
