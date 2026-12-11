package app;
import javax.cache.annotation.CacheResult;
import org.springframework.stereotype.Component;
// JCache annotations without JSR-107 on the class path: no JCache configuration, no proxy.
@Component
public class Prices {
    @CacheResult public String price(String id) { return id; }
}
