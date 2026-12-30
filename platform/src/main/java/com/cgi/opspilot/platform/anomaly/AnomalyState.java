package com.cgi.opspilot.platform.anomaly;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "anomaly_state")
@Getter
@Setter
@NoArgsConstructor
public class AnomalyState {

    @Id
    @Column(name = "environment_id", nullable = false)
    private UUID environmentId;

    @Column(nullable = false)
    private String status = "NORMAL";

    @Column(name = "last_value")
    private Double lastValue;

    @Column(name = "last_at")
    private Instant lastAt;

    @Column(name = "last_delta")
    private Double lastDelta;
}