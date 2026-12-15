package org.springframework.beans.factory.support;
public class RootBeanDefinition extends GenericBeanDefinition {
    public RootBeanDefinition(Class<?> beanClass) { setBeanClass(beanClass); }
}
