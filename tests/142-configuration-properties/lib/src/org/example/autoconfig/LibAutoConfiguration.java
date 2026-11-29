package org.example.autoconfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
// A library auto-configuration, like DataSourceAutoConfiguration: it enables a
// library properties class, bean name "lib-org.example.autoconfig.LibProperties",
// and injects it, as DruidDataSourceWrapper injects DataSourceProperties.
@Configuration
@EnableConfigurationProperties(LibProperties.class)
public class LibAutoConfiguration {
    @Autowired LibProperties properties;
    public LibProperties properties() { return properties; }
}
