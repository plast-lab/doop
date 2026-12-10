package org.springframework.boot.autoconfigure.condition;
import java.lang.annotation.*;
@Target({ElementType.TYPE, ElementType.METHOD}) @Retention(RetentionPolicy.RUNTIME)
public @interface ConditionalOnMissingClass { String[] value() default {}; }
