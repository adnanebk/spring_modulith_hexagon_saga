package com.example.demo;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class ModuleBoundariesAcceptanceTest {

    private final ApplicationModules modules = ApplicationModules.of(DemoApplication.class);

    @Test
    void production_module_graph_obeys_declared_boundaries() {
        modules.verify();

        assertNamedInterface("common", "data");
        assertNamedInterface("common", "events");
        assertNamedInterface("common", "exceptions");
        assertNamedInterface("stock", "public-api");
        assertNamedInterface("coupon", "public-api");
    }

    private void assertNamedInterface(String moduleName, String interfaceName) {
        ApplicationModule module = modules.getModuleByName(moduleName).orElseThrow();
        assertTrue(
                module.getNamedInterfaces().getByName(interfaceName).isPresent(),
                () -> "Expected " + moduleName + " to expose named interface " + interfaceName
        );
    }

}
