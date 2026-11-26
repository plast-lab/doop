package app;
import org.springframework.data.repository.Repository;
// The repository: Spring Data's proxy implements it and delegates
// ItemRepositoryCustom's methods to the ItemRepositoryImpl bean.
public interface ItemRepository extends Repository<Item, Long>, ItemRepositoryCustom {
    Item findByName(String name);
}
