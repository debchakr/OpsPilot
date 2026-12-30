package com.cgi.opspilot.platform.anomaly;

import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.EnvironmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface AnomalyStateRepository extends JpaRepository<AnomalyState, UUID> {

    @Query("""
            select new com.cgi.opspilot.platform.anomaly.AnomalyStateView(
                s.environmentId,
                a.name,
                e.name,
                s.status,
                s.lastValue,
                s.lastDelta,
                s.lastAt,
                e.errorThreshold
            )
            from AnomalyState s
            join EnvironmentEntity e on e.id = s.environmentId
            join ApplicationEntity a on a.id = e.applicationId
            order by a.name, e.name
            """)
    List<AnomalyStateView> findAllStateViews();
}