package org.example.lib;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.GenericBeanDefinition;
// Shaped like Boot's AutoConfigurationPackages: the registrar calls a static helper, which registers a definition
// whose own constructor sets the bean class.
public abstract class Packages {
    public static void register(BeanDefinitionRegistry registry, String... names) {
        registry.registerBeanDefinition("packages", new PackagesDefinition(names));
    }
    static final class PackagesDefinition extends GenericBeanDefinition {
        PackagesDefinition(String... names) { setBeanClass(Holder.class); }
    }
    public static final class Holder {
        public Holder() { }
    }
    public static class Registrar implements org.springframework.context.annotation.ImportBeanDefinitionRegistrar {
        public void registerBeanDefinitions(org.springframework.core.type.AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
            register(registry, "app");
        }
    }
}
