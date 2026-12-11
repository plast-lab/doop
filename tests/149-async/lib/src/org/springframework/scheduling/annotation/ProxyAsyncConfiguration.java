package org.springframework.scheduling.annotation;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
@Configuration
public class ProxyAsyncConfiguration {
    @Bean public AsyncAnnotationBeanPostProcessor asyncAdvisor() { return new AsyncAnnotationBeanPostProcessor(); }
}
