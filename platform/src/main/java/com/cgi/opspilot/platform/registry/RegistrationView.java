package com.cgi.opspilot.platform.registry;

import java.util.List;

public record RegistrationView(
    ApplicationEntity application, List<EnvironmentEntity> environments) {}
