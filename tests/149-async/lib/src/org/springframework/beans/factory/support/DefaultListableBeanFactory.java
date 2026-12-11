package org.springframework.beans.factory.support;
public class DefaultListableBeanFactory implements org.springframework.beans.factory.ListableBeanFactory {
    public Object getBean(String name) { return null; }
    public <T> T getBean(Class<T> type) { return null; }
    public String[] getBeanDefinitionNames() { return new String[0]; }
}
