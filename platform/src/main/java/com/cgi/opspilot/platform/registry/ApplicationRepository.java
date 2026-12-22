package com.cgi.opspilot.platform.registry;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRepository extends JpaRepository<ApplicationEntity, UUID> {
  boolean existsByName(String name);

  Optional<ApplicationEntity> findByName(String name);
}
