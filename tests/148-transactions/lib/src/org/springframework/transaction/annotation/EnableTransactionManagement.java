package org.springframework.transaction.annotation;
import java.lang.annotation.*;
import org.springframework.context.annotation.Import;
@Target(ElementType.TYPE) @Retention(RetentionPolicy.RUNTIME)
@Import(TransactionManagementConfigurationSelector.class)
public @interface EnableTransactionManagement { boolean proxyTargetClass() default false; }
