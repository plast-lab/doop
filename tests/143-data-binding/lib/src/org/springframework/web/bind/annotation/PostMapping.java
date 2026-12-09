package org.springframework.web.bind.annotation;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD) @RequestMapping
public @interface PostMapping { String[] value() default {}; }
