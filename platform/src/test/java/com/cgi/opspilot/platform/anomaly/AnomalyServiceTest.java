package com.cgi.opspilot.platform.anomaly;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.cgi.opspilot.platform.events.AnomalyCleared;
import com.cgi.opspilot.platform.events.AnomalyConfirmed;
import com.cgi.opspilot.platform.events.MetricEventReceived;
import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.ApplicationRepository;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class AnomalyServiceTest {

  @Mock private JdbcTemplate jdbc;
  @Mock private ApplicationRepository applications;
  @Mock private ApplicationEventPublisher events;

  private final UUID applicationId = UUID.randomUUID();
  private final Instant at = Instant.parse("2026-01-01T10:00:00Z");
  private AnomalyService service;

  @BeforeEach
  void setUp() {
    ApplicationEntity app =
        ApplicationEntity.builder()
            .id(applicationId)
            .name("orders")
            .errorThreshold(3)
            .windowSeconds(120)
            .build();
    when(applications.findById(applicationId)).thenReturn(Optional.of(app));
    service = new AnomalyService(jdbc, applications, events);
  }

  @Test
  void firstReadingStoresAnApplicationBaselineWithoutAnAnomaly() {
    when(jdbc.queryForList(anyString(), eq(applicationId))).thenReturn(List.of());

    service.onMetricEventReceived(new MetricEventReceived(applicationId, "errors", 10, at));

    verify(jdbc)
        .update(
            "INSERT INTO anomaly_state (application_id, status, last_value, last_at, last_delta) "
                + "VALUES (?, 'NORMAL', ?, ?, 0)",
            applicationId,
            10.0,
            Timestamp.from(at));
    verifyNoInteractions(events);
  }

  @Test
  void exactApplicationThresholdConfirmsAnAnomalyWithItsConfiguredWindow() {
    when(jdbc.queryForList(anyString(), eq(applicationId)))
        .thenReturn(List.of(Map.of("status", "NORMAL", "last_value", 10.0)));

    service.onMetricEventReceived(new MetricEventReceived(applicationId, "errors", 13, at));

    ArgumentCaptor<AnomalyConfirmed> event = ArgumentCaptor.forClass(AnomalyConfirmed.class);
    verify(events).publishEvent(event.capture());
    assertThat(event.getValue().applicationId()).isEqualTo(applicationId);
    assertThat(event.getValue().value()).isEqualTo(3);
    assertThat(event.getValue().threshold()).isEqualTo(3);
    assertThat(event.getValue().windowSeconds()).isEqualTo(120);
  }

  @Test
  void counterResetBelowThresholdClearsTheApplicationAnomaly() {
    when(jdbc.queryForList(anyString(), eq(applicationId)))
        .thenReturn(List.of(Map.of("status", "ANOMALY", "last_value", 100.0)));

    service.onMetricEventReceived(new MetricEventReceived(applicationId, "errors", 2, at));

    verify(events).publishEvent(new AnomalyCleared(applicationId, AnomalyService.TYPE, at));
    verify(jdbc)
        .update(
            "UPDATE anomaly_state SET status = ?, last_value = ?, last_at = ?, last_delta = ? "
                + "WHERE application_id = ?",
            "NORMAL",
            2.0,
            Timestamp.from(at),
            2.0,
            applicationId);
  }
}
