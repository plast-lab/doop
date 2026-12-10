package app;
import org.springframework.data.repository.CrudRepository;
// An intermediate generic base repository: the domain type is BaseRepository's E.
// A base interface, not a repository itself: Spring Data needs @NoRepositoryBean on it.
@org.springframework.data.repository.NoRepositoryBean
public interface BaseRepository<E> extends CrudRepository<E, Long> {
    E findByCode(String code);
}
