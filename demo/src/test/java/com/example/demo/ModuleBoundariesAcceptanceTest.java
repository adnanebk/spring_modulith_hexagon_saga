package com.example.demo;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import jakarta.annotation.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.belongToAnyOf;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleBoundariesAcceptanceTest {

    private static final List<String> BUSINESS_MODULES =
            List.of("coupon", "order", "payment", "shipping", "stock");

    private static final String BASE_PACKAGE = "com.example.demo";

    private static final String[] ALL_MODULE_PACKAGES = Stream.concat(
            Stream.of(BASE_PACKAGE + ".common.."),
            BUSINESS_MODULES.stream().map(module -> BASE_PACKAGE + "." + module + "..")
    ).toArray(String[]::new);

    private final ApplicationModules modules = ApplicationModules.of(DemoApplication.class);

    private final JavaClasses applicationClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(BASE_PACKAGE);

    @Test
    void production_module_graph_obeys_declared_boundaries() {
        assertFalse(modules.stream().findAny().isEmpty(), "Expected at least one Spring Modulith module");
        modules.verify();

        assertNamedInterface("common", "data");
        assertNamedInterface("common", "events");
        assertNamedInterface("common", "exceptions");
        assertNamedInterface("stock", "public-api");
        assertNamedInterface("coupon", "public-api");
    }

    @ParameterizedTest(name = "hexagonal boundaries for module: {0}")
    @MethodSource("businessModules")
    void business_module_obeys_hexagonal_layer_boundaries(String moduleName) {
        assertLayerDoesNotDependOn(moduleName, "domain", "ports", "application", "infra");
        assertLayerDoesNotDependOn(moduleName, "ports", "application", "infra");
        assertLayerDoesNotDependOn(moduleName, "application", "infra");
    }

    @ParameterizedTest(name = "cross-module interface boundaries for module: {0}")
    @MethodSource("businessModules")
    void business_modules_only_depend_on_allowed_cross_module_interfaces(String moduleName) {
        String moduleRoot = BASE_PACKAGE + "." + moduleName + "..";
        String[] allowedModulePackages = Stream.concat(
                Stream.of(
                        moduleRoot,
                        BASE_PACKAGE + ".common.data..",
                        BASE_PACKAGE + ".common.events..",
                        BASE_PACKAGE + ".common.exceptions..",
                        BASE_PACKAGE + "..ports.."

                ),
                BUSINESS_MODULES.stream()
                        .filter(other -> !other.equals(moduleName))
                        .map(other -> BASE_PACKAGE + "." + other + ".public_api..")
        ).toArray(String[]::new);

        ArchRule rule = noClasses()
                .that().resideInAPackage(moduleRoot)
                .should().dependOnClassesThat(
                        resideInAnyPackage(ALL_MODULE_PACKAGES)
                                .and(not(resideInAnyPackage(allowedModulePackages)))
                )
                .because(moduleName + " should only cross module boundaries via approved interfaces");

        rule.check(applicationClasses);
    }
    @Test
    void common_does_not_depend_on_business_modules() {
        String[] businessPackages = BUSINESS_MODULES.stream()
                .map(module -> BASE_PACKAGE + "." + module + "..")
                .toArray(String[]::new);

        noClasses()
                .that().resideInAPackage(BASE_PACKAGE + ".common..")
                .should().dependOnClassesThat().resideInAnyPackage(businessPackages)
                .because("common is shared by business modules and must not depend on them")
                .check(applicationClasses);
    }
    private static Stream<String> businessModules() {
        return BUSINESS_MODULES.stream();
    }

    private void assertLayerDoesNotDependOn(String moduleName, String sourceLayer, String... forbiddenLayers) {
        String modulePackage = BASE_PACKAGE + "." + moduleName;
        String[] forbiddenPackages = Arrays.stream(forbiddenLayers)
                .map(layer -> modulePackage + "." + layer + "..")
                .toArray(String[]::new);

        ArchRule rule = noClasses()
                .that().resideInAPackage(modulePackage + "." + sourceLayer + "..")
                .should().dependOnClassesThat().resideInAnyPackage(forbiddenPackages)
                .because(moduleName + " must keep its hexagonal dependency direction");

        rule.check(applicationClasses);
    }
    @ParameterizedTest(name = "allowed domain dependencies for module: {0}")
    @MethodSource("businessModules")
    void domain_only_depends_on_allowed_types(String moduleName) {
        String domain = BASE_PACKAGE + "." + moduleName + ".domain..";

        classes()
                .that().resideInAPackage(domain)
                .and(resideInAnyPackage(".application.."))
                .should().onlyDependOnClassesThat(
                        resideInAnyPackage(
                                "java..",
                                domain,
                                BASE_PACKAGE + ".common..",
                                BASE_PACKAGE + ".common.events..",
                                BASE_PACKAGE + ".common.exceptions..")
                                .or(belongToAnyOf(
                                        Service.class,
                                        Component.class,
                                        Transactional.class,
                                        Nullable.class,
                                        Propagation.class,
                                        Isolation.class)))
                .because(moduleName+" domain may only use Spring stereotypes and @Transactional")
                .check(applicationClasses);
    }
    private void assertNamedInterface(String moduleName, String interfaceName) {
        ApplicationModule module = modules.getModuleByName(moduleName).orElseThrow();
        assertTrue(
                module.getNamedInterfaces().getByName(interfaceName).isPresent(),
                () -> "Expected " + moduleName + " to expose named interface " + interfaceName
        );
    }
}