package org.springframework.scheduling.annotation;
import org.springframework.context.annotation.ImportSelector;
// Like Spring's: the proxy mode's configuration.
public class AsyncConfigurationSelector implements ImportSelector {
    public String[] selectImports(Object metadata) {
        return new String[] { ProxyAsyncConfiguration.class.getName() };
    }
}
