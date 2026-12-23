package com.cgi.opspilot.platform;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModularityTests {

    @Test
    void modulesAreWellFormed() {
        ApplicationModules.of(PlatformApplication.class).verify();
    }
}
