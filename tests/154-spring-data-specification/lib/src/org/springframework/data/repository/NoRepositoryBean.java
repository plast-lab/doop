package org.springframework.data.repository;
import java.lang.annotation.*;
@Target(ElementType.TYPE) @Retention(RetentionPolicy.RUNTIME)
public @interface NoRepositoryBean { }
