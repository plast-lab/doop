package org.springframework.beans.factory.support;
public interface BeanDefinitionRegistry {
    void registerBeanDefinition(String name, org.springframework.beans.factory.config.BeanDefinition definition);
}
