package org.springframework.beans.factory.support;
public class GenericBeanDefinition implements org.springframework.beans.factory.config.BeanDefinition {
    private Object beanClass;
    public GenericBeanDefinition() { }
    public void setBeanClass(Class<?> beanClass) { this.beanClass = beanClass; }
}
