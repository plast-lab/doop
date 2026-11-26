package app;
import javax.persistence.Entity;
// An entity: Hibernate maps `status` with an EnumType, built from Status's constants.
@Entity
public class Order {
    static Level DEFAULT_LEVEL;
    private Status status;
    private Unused note() { return null; }
}
