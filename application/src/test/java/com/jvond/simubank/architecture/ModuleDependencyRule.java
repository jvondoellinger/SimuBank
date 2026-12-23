package com.jvond.simubank.architecture;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.*;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

final class ModuleDependencyRule {
    private static final String ROOT = "com.jvond.simubank";
    private static final String APIS = ROOT + ".apis.";
    private static final String SHARED = ROOT + ".shared";

    static final ArchRule MODULE_DEPENDENCIES = classes()
            .that().resideInAnyPackage(ROOT + ".apis..", SHARED + "..")
            .should(new ArchCondition<>("depend only on their own module and shared among SimuBank packages") {
                @Override public void check(JavaClass origin, ConditionEvents events) {
                    String owner = moduleRoot(origin.getPackageName());
                    for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
                        String target = dependency.getTargetClass().getPackageName();
                        if (within(target, ROOT) && !within(target, owner) && !within(target, SHARED)) {
                            events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                        }
                    }
                }
            });

    private ModuleDependencyRule() {}

    private static String moduleRoot(String packageName) {
        if (within(packageName, SHARED)) return SHARED;
        int next = packageName.indexOf('.', APIS.length());
        return next < 0 ? packageName : packageName.substring(0, next);
    }

    private static boolean within(String packageName, String root) {
        return packageName.equals(root) || packageName.startsWith(root + ".");
    }
}
