package com.cgi.opspilot.platform;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/** Fails the build if a module reaches into another module's internals or a dependency cycle appears. */
class ModularityTests {

    @Test
    void modulesAreWellFormed() {
        ApplicationModules.of(PlatformApplication.class).verify();
    }
}
