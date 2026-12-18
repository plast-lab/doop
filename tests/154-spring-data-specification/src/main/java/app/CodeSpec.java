package app;
import javax.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;
// A Specification class (not a lambda): the base implementation calls it the same way.
public class CodeSpec implements Specification<Zone> {
    private final ZoneCriteria criteria;
    public CodeSpec(ZoneCriteria criteria) { this.criteria = criteria; }
    public Predicate toPredicate(Root<Zone> root, CriteriaQuery<?> query, CriteriaBuilder cb) { criteria.getCode(); return null; }
}
