package org.springframework.transaction.annotation;
import org.springframework.context.annotation.ImportSelector;
// Like Spring's: the proxy mode's configuration (and AutoProxyRegistrar, not stubbed here).
public class TransactionManagementConfigurationSelector implements ImportSelector {
    public String[] selectImports(Object metadata) {
        return new String[] { ProxyTransactionManagementConfiguration.class.getName() };
    }
}
