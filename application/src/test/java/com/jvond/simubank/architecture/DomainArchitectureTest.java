package com.jvond.simubank.architecture;

import com.jvond.simubank.architecture.fixtures.domain.AllowedDependencies;
import com.jvond.simubank.architecture.fixtures.domain.ForbiddenDependencies;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static com.jvond.simubank.architecture.DomainDependencyRule.DOMAIN_DEPENDENCIES;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainArchitectureTest {

    @Test
    void everyProductionDomainOnlyUsesAllowedDependencies() {
        JavaClasses production = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.jvond.simubank");

        assertTrue(production.stream().anyMatch(type -> type.getPackageName().contains(".domain")),
                "The architecture scan must include production domain classes.");
        DOMAIN_DEPENDENCIES.check(production);
    }

    @Test
    void javaOptionalReactiveSharedAndOwnDomainDependenciesAreAllowed() {
        DOMAIN_DEPENDENCIES.check(new ClassFileImporter().importClasses(AllowedDependencies.class));
    }

    @ParameterizedTest
    @MethodSource("forbiddenDependencies")
    void externalDependenciesAreRejected(Class<?> fixture) {
        JavaClasses imported = new ClassFileImporter().importClasses(fixture);

        assertTrue(DOMAIN_DEPENDENCIES.evaluate(imported).hasViolation(),
                () -> "The rule must reject " + fixture.getName());
    }

    private static Stream<Class<?>> forbiddenDependencies() {
        return Stream.of(ForbiddenDependencies.Field.class,
                ForbiddenDependencies.MethodCall.class,
                ForbiddenDependencies.GenericType.class,
                ForbiddenDependencies.Inheritance.class,
                ForbiddenDependencies.FrameworkAnnotation.class,
                ForbiddenDependencies.ThrownException.class,
                ForbiddenDependencies.OtherDomain.class);
    }
}
