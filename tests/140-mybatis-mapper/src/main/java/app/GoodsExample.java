package app;
import java.util.ArrayList;
import java.util.List;
// A MyBatis Generator example: only the mapper XML reads its criteria.
public class GoodsExample {
    private final List<Criteria> oredCriteria = new ArrayList<>();
    public List<Criteria> getOredCriteria() { return oredCriteria; }
    public Criteria or() { Criteria c = new Criteria(); oredCriteria.add(c); return c; }
    // As MyBatis Generator writes it: the criteria live in a non-public class, so
    // javac gives the public Criteria bridge methods (no generic signature) for
    // the public methods it inherits.
    protected abstract static class GeneratedCriteria {
        protected final List<Criterion> criteria = new ArrayList<>();
        public boolean isValid() { return criteria.size() > 0; }
        public List<Criterion> getCriteria() { return criteria; }
        public Criteria andNameEqualTo(String value) { criteria.add(new Criterion("name =", value)); return (Criteria) this; }
        // Not read by the XML.
        public String getUnused() { return "unused"; }
    }
    public static class Criteria extends GeneratedCriteria {
    }
    public static class Criterion {
        private final String condition;
        private final Object value;
        Criterion(String condition, Object value) { this.condition = condition; this.value = value; }
        public String getCondition() { return condition; }
        public Object getValue() { return value; }
        public boolean isNoValue() { return value == null; }
        public boolean isSingleValue() { return value != null; }
        // Not read by the XML.
        public String getTypeHandler() { return null; }
    }
}
