package org.springframework.aop.interceptor;
import java.util.concurrent.Executor;
import org.aopalliance.aop.Advice;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryAware;
import org.springframework.core.task.TaskExecutor;
// Stands for Spring's: submits the call to the TaskExecutor bean.
public class AsyncExecutionInterceptor implements MethodInterceptor, Advice, BeanFactoryAware {
    BeanFactory beanFactory;
    public void setBeanFactory(BeanFactory beanFactory) { this.beanFactory = beanFactory; }
    public Object invoke(final MethodInvocation invocation) throws Throwable {
        Executor executor = beanFactory.getBean(TaskExecutor.class);
        executor.execute(new Runnable() { public void run() { try { invocation.proceed(); } catch (Throwable t) { } } });
        return null;
    }
}
