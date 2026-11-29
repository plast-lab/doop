package app;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
// Only with the "prod" profile, which is not active: ProdProperties is no bean.
@Configuration
@Profile("prod")
@EnableConfigurationProperties(ProdProperties.class)
public class ProdConfig { }
