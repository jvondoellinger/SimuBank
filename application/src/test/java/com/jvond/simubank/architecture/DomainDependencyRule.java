package com.jvond.simubank.architecture;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

final class DomainDependencyRule {

    static final ArchRule DOMAIN_DEPENDENCIES = classes()
            .that().resideInAPackage("..domain..")
            .should(new ArchCondition<>("depend only on their own domain, shared, Java, or reactive packages") {
                @Override
                public void check(JavaClass origin, ConditionEvents events) {
                    String domain = domainRoot(origin.getPackageName());
                    for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                        if (!isAllowed(domain, dependency.getTargetClass())) {
                            events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                        }
                    }
                }
            });

    private DomainDependencyRule() {
    }

    private static boolean isAllowed(String domain, JavaClass target) {
        String targetPackage = target.getPackageName();
        return target.isPrimitive()
                || isWithin(targetPackage, domain)
                || isWithin(targetPackage, "com.jvond.simubank.shared")
                || isWithin(targetPackage, "java")
                || isWithin(targetPackage, "reactor")
                || isWithin(targetPackage, "org.reactivestreams");
    }

    private static boolean isWithin(String packageName, String root) {
        return packageName.equals(root) || packageName.startsWith(root + ".");
    }

    private static String domainRoot(String packageName) {
        int domainIndex = packageName.indexOf(".domain.");
        return domainIndex >= 0 ? packageName.substring(0, domainIndex + ".domain".length()) : packageName;
    }
}
