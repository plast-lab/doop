package org.springframework.scheduling.annotation;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryAware;
// Like Spring's: makes the advisor when it gets the bean factory (and proxies the async beans).
public class AsyncAnnotationBeanPostProcessor implements BeanFactoryAware {
    AsyncAnnotationAdvisor advisor;
    public void setBeanFactory(BeanFactory beanFactory) {
        AsyncAnnotationAdvisor advisor = new AsyncAnnotationAdvisor();
        advisor.setBeanFactory(beanFactory);
        this.advisor = advisor;
    }
}
