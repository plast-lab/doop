package org.example.auto;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
// The program has no servlet API: the application is not a web application.
@Configuration
@ConditionalOnWebApplication
public class WebOnlyAutoConfiguration {
    @Bean public WebThing webThing() { return new WebThing(); }
}
