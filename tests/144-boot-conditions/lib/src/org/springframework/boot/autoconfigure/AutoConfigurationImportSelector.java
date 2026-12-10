package org.springframework.boot.autoconfigure;
import org.springframework.context.annotation.DeferredImportSelector;
// Reads META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
// (ImportCandidates.load) and filters the candidates by their conditions.
public class AutoConfigurationImportSelector implements DeferredImportSelector {
    public String[] selectImports(Object importingClassMetadata) { return new String[0]; }
}
