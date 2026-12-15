package org.springframework.beans.factory.support;
public class DefaultListableBeanFactory implements org.springframework.beans.factory.ListableBeanFactory, BeanDefinitionRegistry {
    public Object getBean(String name) { return null; }
    public String[] getBeanDefinitionNames() { return new String[0]; }
    public void registerBeanDefinition(String name, org.springframework.beans.factory.config.BeanDefinition definition) { }
}
