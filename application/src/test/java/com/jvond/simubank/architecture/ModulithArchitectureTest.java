package com.jvond.simubank.architecture;

import com.jvond.simubank.SimubankApplication;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Set;
import java.util.stream.Collectors;

class ModulithArchitectureTest {
    @Test void verifiesEachBusinessModuleIndependently() {
        ApplicationModules modules = ApplicationModules.of(SimubankApplication.class);
        Set<String> packages = modules.stream().map(module -> module.getBasePackage().getName()).collect(Collectors.toSet());
        assertTrue(packages.containsAll(Set.of("com.jvond.simubank.apis.users",
                "com.jvond.simubank.apis.authentication", "com.jvond.simubank.shared")),
                () -> "Expected independently detected modules, found: " + packages);
        modules.verify();
    }
}
