package app;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
@Component
public class CatalogService implements Catalog {
    @Cacheable("items") public String find(String id) { return id; }
}
