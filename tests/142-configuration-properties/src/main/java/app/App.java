package app;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
// Scans app.props for @ConfigurationProperties classes; app.other is not scanned.
@SpringBootApplication
@ConfigurationPropertiesScan("app.props")
public class App { public static void main(String[] args) { SpringApplication.run(App.class, args); } }
