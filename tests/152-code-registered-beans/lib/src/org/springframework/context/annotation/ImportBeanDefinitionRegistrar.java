package org.springframework.context.annotation;
public interface ImportBeanDefinitionRegistrar {
    void registerBeanDefinitions(org.springframework.core.type.AnnotationMetadata metadata,
                                 org.springframework.beans.factory.support.BeanDefinitionRegistry registry);
}
