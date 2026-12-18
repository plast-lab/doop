package org.springframework.data.jpa.repository.support;
import javax.persistence.EntityManager;
import javax.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
// The shape of Spring Data JPA's base implementation: the Specification methods build a criteria
// query with the EntityManager and call the Specification back.
public class SimpleJpaRepository<T, ID> implements CrudRepository<T, ID>, JpaSpecificationExecutor<T> {
    private final EntityManager em;
    public SimpleJpaRepository(EntityManager em) { this.em = em; }
    public java.util.List<T> findAll(Specification<T> spec) { applySpecificationToCriteria(spec, null); return new java.util.ArrayList<T>(); }
    public long count(Specification<T> spec) { applySpecificationToCriteria(spec, null); return 0; }
    private <S> Root<T> applySpecificationToCriteria(Specification<T> spec, CriteriaQuery<S> query) {
        CriteriaBuilder builder = em.getCriteriaBuilder();
        Root<T> root = null;
        Predicate predicate = spec.toPredicate(root, query, builder);
        return root;
    }
}
