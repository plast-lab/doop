package app;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
// Servlet and ConfigurableWebApplicationContext are on the classpath, DispatcherHandler
// is not: a servlet web application, whose context is an
// AnnotationConfigServletWebServerApplicationContext.
@SpringBootApplication
public class App { public static void main(String[] args) { SpringApplication.run(App.class, args); } }
