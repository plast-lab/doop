package app;
import java.util.List;
import org.springframework.data.repository.Repository;
// The repository: Spring Data's proxy implements it. Its query methods return
// Items (the type argument); ItemRepositoryCustom's methods are delegated to the
// ItemRepositoryImpl bean, StampFragment's to the StampFragmentImpl bean.
public interface ItemRepository extends Repository<Item, Long>, ItemRepositoryCustom, StampFragment {
    Item findByName(String name);
    List<Item> findByKind(String kind);
}
