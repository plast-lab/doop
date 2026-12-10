package org.springframework.boot.autoconfigure;
import java.lang.annotation.*;
import org.springframework.context.annotation.Import;
@Target(ElementType.TYPE) @Retention(RetentionPolicy.RUNTIME)
@Import(AutoConfigurationImportSelector.class)
public @interface EnableAutoConfiguration {
    Class<?>[] exclude() default {};
    String[] excludeName() default {};
}
