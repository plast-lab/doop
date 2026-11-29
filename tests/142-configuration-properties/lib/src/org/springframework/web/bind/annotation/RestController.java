package org.springframework.web.bind.annotation;
import java.lang.annotation.*;
@Target({ElementType.TYPE}) @Retention(RetentionPolicy.RUNTIME)
public @interface RestController { String value() default ""; }
