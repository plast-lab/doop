package app;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.GenericBeanDefinition;
import org.springframework.beans.factory.support.RootBeanDefinition;
public class AppRegistrar implements org.springframework.context.annotation.ImportBeanDefinitionRegistrar {
    public void registerBeanDefinitions(org.springframework.core.type.AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
        GenericBeanDefinition clock = new GenericBeanDefinition();
        clock.setBeanClass(Clock.class);
        registry.registerBeanDefinition("clock", clock);
        registry.registerBeanDefinition("reporter", new RootBeanDefinition(Reporter.class));
        System.out.println(Unused.class.getName());   // a class literal that names no definition
    }
}
