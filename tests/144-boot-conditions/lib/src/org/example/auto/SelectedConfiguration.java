package org.example.auto;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
@Configuration
public class SelectedConfiguration {
    @Bean public Selected selected() { return new Selected(); }
}
