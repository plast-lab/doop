package app;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
// Enables the repositories under app (the annotated class's package), as a Spring Data JPA application does.
@Configuration @EnableJpaRepositories
public class RepositoryConfig { }
