package app;
import javax.servlet.ServletRequest;
import javax.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.ResourceLoader;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
@RestController
public class Holder {
    @Autowired ApplicationContext context;   // the context
    @Autowired ResourceLoader loader;        // the context
    @Autowired BeanFactory factory;          // the bean factory only (the context is not registered under BeanFactory)
    @Autowired ListableBeanFactory listable; // the bean factory
    @Autowired HttpServletRequest request;   // a request-scoped proxy implementing HttpServletRequest
    @Autowired ServletRequest plain;         // a request-scoped proxy implementing ServletRequest
    // Two candidates, the context and the Publisher bean: the resolvable dependency
    // wins, although the field's name is the bean's name.
    @Autowired ApplicationEventPublisher publisher;
    @GetMapping
    public Object show() { return context.getBean("x") + "" + loader + factory + listable + request.getMethod() + plain + publisher; }
}
