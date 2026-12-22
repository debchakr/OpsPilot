package com.cgi.opspilot.platform.registry;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnvironmentRepository extends JpaRepository<EnvironmentEntity, UUID> {
  List<EnvironmentEntity> findByApplicationId(UUID applicationId);

  List<EnvironmentEntity> findByEnabledTrue();

  boolean existsByApplicationIdAndName(UUID applicationId, String name);
}
