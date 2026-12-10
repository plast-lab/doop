package org.example.auto;
import java.lang.annotation.*;
import org.springframework.context.annotation.Import;
// Like @EnableTransactionManagement: imports what its selector selects.
@Target(ElementType.TYPE) @Retention(RetentionPolicy.RUNTIME)
@Import(SelectedImportSelector.class)
public @interface EnableSelected { boolean proxy() default true; }
