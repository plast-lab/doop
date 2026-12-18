package app;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
public interface ZoneRepository extends CrudRepository<Zone, Long>, JpaSpecificationExecutor<Zone> { }
