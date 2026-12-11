package org.springframework.beans.factory;
public interface BeanFactory { Object getBean(String name); <T> T getBean(Class<T> type); }
