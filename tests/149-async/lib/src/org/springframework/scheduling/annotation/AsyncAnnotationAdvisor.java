package org.springframework.scheduling.annotation;
import org.aopalliance.aop.Advice;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryAware;
// Like Spring's: the interceptor is made in buildAdvice and kept in advice.
public class AsyncAnnotationAdvisor implements BeanFactoryAware {
    private Advice advice;
    public AsyncAnnotationAdvisor() { this.advice = buildAdvice(); }
    protected Advice buildAdvice() { return new AnnotationAsyncExecutionInterceptor(); }
    public void setBeanFactory(BeanFactory beanFactory) {
        if (this.advice instanceof BeanFactoryAware) ((BeanFactoryAware) this.advice).setBeanFactory(beanFactory);
    }
    public Advice getAdvice() { return advice; }
}
