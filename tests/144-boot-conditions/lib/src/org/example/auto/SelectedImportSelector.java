package org.example.auto;
import org.springframework.context.annotation.ImportSelector;
// Like TransactionManagementConfigurationSelector: the configuration depends on a mode.
public class SelectedImportSelector implements ImportSelector {
    public String[] selectImports(Object importingClassMetadata) {
        boolean proxy = importingClassMetadata != null;
        return proxy ? new String[] { SelectedConfiguration.class.getName() }
                     : new String[] { "org.example.auto.OtherSelectedConfiguration" };
    }
}
