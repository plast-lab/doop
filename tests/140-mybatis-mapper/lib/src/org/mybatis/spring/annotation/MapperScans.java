package org.mybatis.spring.annotation;

import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE)
public @interface MapperScans { MapperScan[] value(); }
