package org.springframework.scheduling.annotation;
import java.lang.annotation.*;
import org.springframework.context.annotation.Import;
@Target(ElementType.TYPE) @Retention(RetentionPolicy.RUNTIME)
@Import(AsyncConfigurationSelector.class)
public @interface EnableAsync { boolean proxyTargetClass() default false; }
