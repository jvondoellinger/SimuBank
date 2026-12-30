package com.jvond.simubank.architecture;

import com.jvond.simubank.SimubankApplication;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Set;
import java.util.HashSet;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.stream.Collectors;

class ModulithArchitectureTest {
    @Test
    void verifiesEachBusinessModuleIndependently() {
        ApplicationModules modules = ApplicationModules.of(SimubankApplication.class);
        Set<String> packages = modules.stream()
            .map(module -> module.getBasePackage().getName())
            .collect(Collectors.toSet());
        String prefix = "com.jvond.simubank.apis.";
        Set<String> expected = new HashSet<>(
            Set.of("com.jvond.simubank.shared", prefix + "users", prefix + "authentication"));
        new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.jvond.simubank.apis")
            .stream()
            .map(type -> type.getPackageName())
            .filter(name -> name.startsWith(prefix))
            .map(name -> name.substring(prefix.length()).split("\\.", 2)[0])
            .map(name -> prefix + name)
            .forEach(expected::add);
        assertTrue(packages.containsAll(expected),
            () -> "Expected independent module declarations for " + expected + ", found: " + packages);
        modules.verify();
    }
}
