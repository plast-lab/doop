package org.example.autoconfig;
import com.absent.Thing;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
// Listed for auto-configuration, but its class condition fails: com.absent.Thing is not in the
// program (only JPhantom's stand-in for it), so Boot skips it and AbsentProperties is no bean.
@Configuration
@ConditionalOnClass(Thing.class)
@EnableConfigurationProperties(AbsentProperties.class)
public class AbsentAutoConfiguration {
    @org.springframework.beans.factory.annotation.Autowired AbsentProperties properties;
    Thing thing;
}
