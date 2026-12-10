package org.springframework.transaction.annotation;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.interceptor.TransactionInterceptor;
@Configuration
public class ProxyTransactionManagementConfiguration {
    @Bean public TransactionInterceptor transactionInterceptor() { return new TransactionInterceptor(); }
}
