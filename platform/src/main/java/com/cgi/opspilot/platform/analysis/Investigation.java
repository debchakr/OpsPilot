package com.cgi.opspilot.platform.analysis;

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
@Table(name = "investigation")
@Getter
@Setter
@NoArgsConstructor
class Investigation {
    @Id
    private UUID InvestigationId = UUID.randomUUID();

    private UUID tenantId;

    private String appName;

    private String triggerEventId;

    private UUID anomalyEventId;

    private long errorCount;

    private String confidence;

    @Column(columnDefinition = "text")
    private String rootCause;

    @Column(columnDefinition = "text")
    private String recommendedActions;

    @Column(columnDefinition = "text")
    private String whereToLookNext;

    @Column(columnDefinition = "text")
    private String evidence;

    private String proposedAction;

    private String model;

    private Instant createdAt = Instant.now();
}
