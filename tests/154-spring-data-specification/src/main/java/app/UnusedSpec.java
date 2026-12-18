package app;
import javax.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;
// Never passed to a repository: nothing calls it.
public class UnusedSpec implements Specification<Zone> {
    public Predicate toPredicate(Root<Zone> root, CriteriaQuery<?> query, CriteriaBuilder cb) { return null; }
}
