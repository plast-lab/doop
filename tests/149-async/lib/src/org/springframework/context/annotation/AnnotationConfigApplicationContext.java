package org.springframework.context.annotation;
public class AnnotationConfigApplicationContext implements org.springframework.context.ConfigurableApplicationContext {
    public AnnotationConfigApplicationContext(Class<?>... componentClasses) { }
    public Object getBean(String name) { return null; }
    public <T> T getBean(Class<T> type) { return null; }
    public String[] getBeanDefinitionNames() { return new String[0]; }
}
