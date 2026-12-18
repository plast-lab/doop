package org.springframework.web.bind.annotation;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD)
@org.springframework.web.bind.annotation.RequestMapping
public @interface GetMapping { String[] value() default {}; }
