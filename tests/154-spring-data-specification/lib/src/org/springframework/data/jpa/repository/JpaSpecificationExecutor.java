package org.springframework.data.jpa.repository;
import org.springframework.data.jpa.domain.Specification;
public interface JpaSpecificationExecutor<T> {
    java.util.List<T> findAll(Specification<T> spec);
    long count(Specification<T> spec);
}
