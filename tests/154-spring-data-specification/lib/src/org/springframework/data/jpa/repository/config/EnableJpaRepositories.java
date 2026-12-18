package org.springframework.data.jpa.repository.config;
import java.lang.annotation.*;
import org.springframework.context.annotation.Import;
@Target(ElementType.TYPE) @Retention(RetentionPolicy.RUNTIME) @Import(JpaRepositoriesRegistrar.class)
public @interface EnableJpaRepositories { String[] value() default {}; String[] basePackages() default {}; Class<?>[] basePackageClasses() default {}; }
