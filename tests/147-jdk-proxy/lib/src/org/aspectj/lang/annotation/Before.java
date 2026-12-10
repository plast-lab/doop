package org.aspectj.lang.annotation;
import java.lang.annotation.*;
@Target(ElementType.METHOD) @Retention(RetentionPolicy.RUNTIME)
public @interface Before { String value() default ""; String argNames() default ""; }
