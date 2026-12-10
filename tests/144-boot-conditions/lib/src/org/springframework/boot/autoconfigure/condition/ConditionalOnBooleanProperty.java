package org.springframework.boot.autoconfigure.condition;
import java.lang.annotation.*;
@Target({ElementType.TYPE, ElementType.METHOD}) @Retention(RetentionPolicy.RUNTIME)
public @interface ConditionalOnBooleanProperty {
    String[] value() default {}; String prefix() default ""; String[] name() default {};
    boolean havingValue() default true; boolean matchIfMissing() default false;
}
