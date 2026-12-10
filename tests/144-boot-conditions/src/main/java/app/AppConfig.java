package app;
import org.example.auto.EnableSelected;
import org.example.auto.Mapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
@Configuration
@EnableSelected
public class AppConfig {
    @Bean public Mapper appMapper() { return new Mapper(); }
}
