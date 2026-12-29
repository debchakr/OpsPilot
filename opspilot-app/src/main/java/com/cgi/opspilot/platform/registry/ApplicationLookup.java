package com.cgi.opspilot.platform.registry;

import java.util.Optional;
import java.util.UUID;

public interface ApplicationLookup {

    Optional<ApplicationDetails> findById(UUID id);

    Optional<ApplicationDetails> findByName(String name);
}
