package com.cgi.opspilot.platform.registry;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EnvironmentRepository extends JpaRepository<EnvironmentEntity, UUID> {
    List<EnvironmentEntity> findByApplicationId(UUID applicationId);
    List<EnvironmentEntity> findByEnabledTrue();
    boolean existsByApplicationIdAndName(UUID applicationId, String name);
}
