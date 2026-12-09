package org.springframework.web.bind.annotation;
import java.lang.annotation.*;
import org.springframework.stereotype.Controller;
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE) @Controller @ResponseBody
public @interface RestController { String value() default ""; }
