package com.example.demo;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.annotation.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.belongToAnyOf;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.*;

class ModuleBoundariesAcceptanceTest {

    private static final String BASE_PACKAGE = "com.example.demo";

    private static final List<String> BUSINESS_MODULES =
            List.of("coupon", "order", "payment", "shipping", "stock");

    private static final Class<?>[] ALLOWED_APPLICATION_TYPES = {
            // Spring stereotypes and events
            Service.class,
            Component.class,
            ApplicationEventPublisher.class,
            Transactional.class,
            Propagation.class,
            Isolation.class,
            Backoff.class,
            PessimisticLockingFailureException.class,
            ObjectOptimisticLockingFailureException.class,
            Nullable.class,
            StringUtils.class,
            CollectionUtils.class,
            Logger.class,
            LoggerFactory.class
    };

    private static final ApplicationModules MODULES = ApplicationModules.of(DemoApplication.class);

    private static final JavaClasses APPLICATION_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(BASE_PACKAGE);

    @Test
    void production_module_graph_obeys_declared_boundaries() {
        assertTrue(MODULES.stream().findAny().isPresent(), "Expected at least one Spring Modulith module");
        MODULES.verify();
    }

    @Test
    void every_module_is_covered_by_these_rules() {
        Set<String> expected = Stream.concat(BUSINESS_MODULES.stream(), Stream.of("common"))
                .collect(Collectors.toSet());

        Set<String> actual = MODULES.stream()
                .map(module -> module.getIdentifier().toString())
                .collect(Collectors.toSet());

        assertEquals(expected, actual, "Update BUSINESS_MODULES when modules change");
    }

    @Test
    void modules_expose_expected_named_interfaces() {
        assertNamedInterface("common", "data");
        assertNamedInterface("common", "events");
        assertNamedInterface("common", "exceptions");
        assertNamedInterface("stock", "public-api");
        assertNamedInterface("coupon", "public-api");
    }

    @Test
    void common_does_not_depend_on_business_modules() {
        String[] businessPackages = BUSINESS_MODULES.stream()
                .map(module -> packageOf(module))
                .toArray(String[]::new);

        noClasses()
                .that().resideInAPackage(packageOf("common"))
                .should().dependOnClassesThat().resideInAnyPackage(businessPackages)
                .because("common is shared by business modules and must not depend on them")
                .check(APPLICATION_CLASSES);
    }

    @ParameterizedTest(name = "every class belongs to a layer: {0}")
    @MethodSource("businessModules")
    void business_module_classes_belong_to_a_layer(String moduleName) {
        classes()
                .that().resideInAPackage(packageOf(moduleName))
                .and().doNotHaveSimpleName("package-info")
                .should().resideInAnyPackage(
                        packageOf(moduleName, "domain"),
                        packageOf(moduleName, "ports"),
                        packageOf(moduleName, "application"),
                        packageOf(moduleName, "infra"),
                        packageOf(moduleName, "public_api"))
                .check(APPLICATION_CLASSES);
    }
    @ParameterizedTest(name = "every class belongs to a layer: {0}")
    @MethodSource("businessModules")
    void business_module_obeys_hexagonal_layer_boundaries(String moduleName) {
        // Domain: only Java, common and itself
        classes()
                .that().resideInAPackage(packageOf(moduleName, "domain"))
                .should().onlyDependOnClassesThat(
                        resideInAnyPackage(
                                "java..", packageOf("common"), packageOf(moduleName, "domain"))
                                .or(belongToAnyOf(Nullable.class)))
                .because(moduleName + " domain must stay framework free")
                .check(APPLICATION_CLASSES);

        assertLayerDoesNotDependOn(moduleName, "ports", "application", "infra");
        assertLayerDoesNotDependOn(moduleName, "application", "infra");

        // Public API: a standalone contract (a module may not have one)
        noClasses()
                .that().resideInAPackage(packageOf(moduleName, "public_api"))
                .should().dependOnClassesThat().resideInAnyPackage(
                        packageOf(moduleName, "domain"),
                        packageOf(moduleName, "ports"),
                        packageOf(moduleName, "application"),
                        packageOf(moduleName, "infra"))
                .allowEmptyShould(true)
                .check(APPLICATION_CLASSES);
    }

    @ParameterizedTest(name = "cross-module boundaries for module: {0}")
    @MethodSource("businessModules")
    void business_modules_only_communicate_through_inbound_ports(String moduleName) {
        List<String> others = BUSINESS_MODULES.stream()
                .filter(other -> !other.equals(moduleName))
                .toList();

        String[] otherPackages = others.stream()
                .map(other -> packageOf(other))
                .toArray(String[]::new);

        String[] otherApis = others.stream()
                .flatMap(other -> Stream.of(
                        packageOf(other, "public_api"),
                        packageOf(other, "ports", "in")))
                .toArray(String[]::new);

        noClasses()
                .that().resideInAPackage(packageOf(moduleName))
                .and().resideOutsideOfPackages(
                        packageOf(moduleName, "application"),
                        packageOf(moduleName, "infra"))
                .should().dependOnClassesThat().resideInAnyPackage(otherPackages)
                .because("only " + moduleName + " application and infra may talk to other modules")
                .check(APPLICATION_CLASSES);

        noClasses()
                .that().resideInAPackage(packageOf(moduleName))
                .should().dependOnClassesThat(
                        resideInAnyPackage(otherPackages)
                                .and(not(resideInAnyPackage(otherApis))))
                .because(moduleName + " may use only the public API or inbound ports of other modules")
                .check(APPLICATION_CLASSES);
    }

    @ParameterizedTest(name = "allowed application dependencies for module: {0}")
    @MethodSource("businessModules")
    void application_only_depends_on_allowed_types(String moduleName) {
        String[] allowedPackages = {
                "java..",
                packageOf("common"),
                packageOf(moduleName, "domain"),
                packageOf(moduleName, "application"),
                packageOf(moduleName, "ports"),
                BASE_PACKAGE + "..public_api..", // public API of any module
                BASE_PACKAGE + "..ports.in.." // inbound ports of any module
        };

        classes()
                .that().resideInAPackage(packageOf(moduleName, "application"))
                .should().onlyDependOnClassesThat(
                        resideInAnyPackage(allowedPackages)
                                .or(belongToAnyOf(ALLOWED_APPLICATION_TYPES)))
                .because(moduleName + " application may depend only on Java, common, its own domain, "
                        + "ports and application, any public API or inbound ports, "
                        + "and explicitly allowed framework types")
                .check(APPLICATION_CLASSES);
    }

    private static List<String> businessModules() {
        return BUSINESS_MODULES;
    }

    private static String packageOf(String... segments) {
        return BASE_PACKAGE + "." + String.join(".", segments) + "..";
    }

    private static void assertLayerDoesNotDependOn(
            String moduleName, String sourceLayer, String... forbiddenLayers) {
        String[] forbiddenPackages = Arrays.stream(forbiddenLayers)
                .map(layer -> packageOf(moduleName, layer))
                .toArray(String[]::new);

        noClasses()
                .that().resideInAPackage(packageOf(moduleName, sourceLayer))
                .should().dependOnClassesThat().resideInAnyPackage(forbiddenPackages)
                .because(moduleName + " must keep its hexagonal dependency direction")
                .check(APPLICATION_CLASSES);
    }

    private static void assertNamedInterface(String moduleName, String interfaceName) {
        ApplicationModule module = MODULES.getModuleByName(moduleName).orElseThrow();
        assertTrue(
                module.getNamedInterfaces().getByName(interfaceName).isPresent(),
                () -> "Expected " + moduleName + " to expose named interface " + interfaceName);
    }
}