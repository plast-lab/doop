package app;
import org.springframework.data.repository.CrudRepository;
// An intermediate generic base repository: the domain type is BaseRepository's E.
public interface BaseRepository<E> extends CrudRepository<E, Long> {
    E findByCode(String code);
}
