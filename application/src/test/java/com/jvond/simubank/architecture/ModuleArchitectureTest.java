package com.jvond.simubank.architecture;

import com.jvond.simubank.apis.modulefixture.ModuleFixtures;
import com.jvond.simubank.shared.architecturefixture.SharedFixture;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.jvond.simubank.architecture.ModuleDependencyRule.MODULE_DEPENDENCIES;
import static org.junit.jupiter.api.Assertions.*;

class ModuleArchitectureTest {
    @Test
    void productionModulesHaveNoDirectDependenciesOnEachOther() {
        var classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.jvond.simubank");
        assertTrue(
            classes.stream().anyMatch(type -> type.getPackageName().startsWith("com.jvond.simubank.apis.users")));
        assertTrue(classes.stream()
            .anyMatch(type -> type.getPackageName().startsWith("com.jvond.simubank.apis.authentication")));
        MODULE_DEPENDENCIES.check(classes);
    }

    @Test
    void sharedContractsAreAllowed() {
        MODULE_DEPENDENCIES.check(new ClassFileImporter().importClasses(ModuleFixtures.Allowed.class));
    }

    @Test
    void rejectsDependenciesFromEveryLayerIncludingMethodCallsAndGenericReturnTypes() {
        for (Class<?> fixture : new Class<?>[]{ModuleFixtures.OtherModuleField.class,
                ModuleFixtures.OtherModuleMethod.class, ModuleFixtures.OtherModuleGeneric.class,
                ModuleFixtures.CompositionRoot.class, SharedFixture.class}) {
            assertTrue(MODULE_DEPENDENCIES.evaluate(new ClassFileImporter().importClasses(fixture)).hasViolation(),
                () -> "Expected violation in " + fixture.getName());
        }
    }
}
