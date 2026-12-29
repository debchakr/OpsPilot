package com.cgi.opspilot.platform;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

import static org.assertj.core.api.Assertions.assertThat;

class ModularityTests {

    @Test
    void modulesAreWellFormed() {
        ApplicationModules.of(PlatformApplication.class).verify();
    }

    @Test
    void detectsFunctionalModulesWithoutTreatingSharedEventsAsAModule() {
        ApplicationModules modules = ApplicationModules.of(PlatformApplication.class);

        assertThat(modules.stream().map(module -> module.getIdentifier().toString()))
                .containsExactlyInAnyOrder("registry", "intake", "anomaly", "evidence", "knowledge", "investigation", "appdatasource", "common");
        assertThat(modules.getModuleByType(com.cgi.opspilot.platform.events.MetricEventReceived.class)).isEmpty();
        assertThat(modules.getModuleByName("registry").orElseThrow()
                .isExposed(com.cgi.opspilot.platform.registry.internal.ApplicationService.class)).isFalse();
    }
}
