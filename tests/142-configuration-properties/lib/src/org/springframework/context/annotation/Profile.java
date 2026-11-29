package org.springframework.context.annotation;
import java.lang.annotation.*;
@Target({ElementType.TYPE}) @Retention(RetentionPolicy.RUNTIME)
public @interface Profile { String[] value(); }
