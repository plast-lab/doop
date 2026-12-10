package app;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
// Spring AOP with its default proxies: a JDK proxy for a bean with interfaces.
@Configuration
@EnableAspectJAutoProxy
public class AppConfig { }
