package org.example.auto;
import org.springframework.boot.autoconfigure.condition.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
// Like Boot's own auto-configurations: beans that back off or switch on by condition.
@Configuration
public class ToolsAutoConfiguration {
    // The application defines its own Mapper bean: this one backs off.
    @Bean @ConditionalOnMissingBean public Mapper libMapper() { return new Mapper(); }
    // No Clock bean in the application: this one is registered.
    @Bean @ConditionalOnMissingBean public Clock libClock() { return new Clock(); }
    // feature.enabled=false in application.properties.
    @Bean @ConditionalOnProperty(name = "feature.enabled", havingValue = "true") public Feature feature() { return new Feature(); }
    // greeter.enabled is not set; matchIfMissing.
    @Bean @ConditionalOnBooleanProperty(name = "greeter.enabled", matchIfMissing = true) public Greeter greeter() { return new Greeter(); }
    // other.key is not set.
    @Bean @ConditionalOnProperty(prefix = "other", name = "key") public Other other() { return new Other(); }
    // yaml.flag is set in application.yml only.
    @Bean @ConditionalOnProperty("yaml.flag") public YamlThing yamlThing() { return new YamlThing(); }
    // A member configuration class (ConfigurationClassParser.processMemberClasses).
    @Configuration
    public static class NestedConfiguration {
        @Bean public Nested nested() { return new Nested(); }
    }
}
