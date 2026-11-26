package app;
import org.springframework.data.repository.Repository;
// A repository that extends none of LooseRepositoryImpl's interfaces.
public interface LooseRepository extends Repository<Item, Long> {
}
