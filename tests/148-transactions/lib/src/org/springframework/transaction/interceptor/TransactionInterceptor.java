package org.springframework.transaction.interceptor;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
// Stands for Spring's: begins and ends a transaction around the call.
public class TransactionInterceptor implements MethodInterceptor {
    public Object invoke(MethodInvocation invocation) throws Throwable { begin(); return null; }
    public void begin() { }
}
