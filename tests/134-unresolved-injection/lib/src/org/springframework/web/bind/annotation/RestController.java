package org.springframework.web.bind.annotation;

import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE)
@org.springframework.stereotype.Controller @org.springframework.web.bind.annotation.ResponseBody
public @interface RestController {}
