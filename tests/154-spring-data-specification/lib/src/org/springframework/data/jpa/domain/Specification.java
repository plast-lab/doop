package org.springframework.data.jpa.domain;
import javax.persistence.criteria.*;
public interface Specification<T> extends java.io.Serializable {
    Predicate toPredicate(Root<T> root, CriteriaQuery<?> query, CriteriaBuilder cb);
}
