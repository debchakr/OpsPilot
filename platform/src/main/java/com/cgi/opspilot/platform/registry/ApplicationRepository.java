package com.cgi.opspilot.platform.registry;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ApplicationRepository extends JpaRepository<ApplicationEntity, UUID> {
    boolean existsByName(String name);
    Optional<ApplicationEntity> findByName(String name);
}
