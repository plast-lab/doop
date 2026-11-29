package app;
import java.util.ArrayList;
import java.util.List;
// A MyBatis Generator example: only the mapper XML reads its criteria.
public class GoodsExample {
    private final List<Criteria> oredCriteria = new ArrayList<>();
    public List<Criteria> getOredCriteria() { return oredCriteria; }
    public Criteria or() { Criteria c = new Criteria(); oredCriteria.add(c); return c; }
    public static class Criteria {
        public boolean isValid() { return true; }
    }
}
