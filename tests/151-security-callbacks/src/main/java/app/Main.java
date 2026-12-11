package app;
import org.springframework.security.config.annotation.web.configurers.HttpBasicConfigurer;
import org.springframework.security.web.FilterChainProxy;
public class Main {
    public static void main(String[] args) {
        new FilterChainProxy();
        new HttpBasicConfigurer().authenticationEntryPoint(new Ep());
    }
}
