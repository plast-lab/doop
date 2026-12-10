package org.springframework.stereotype;

import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE)
@org.springframework.stereotype.Component
public @interface Service { String value() default ""; }
