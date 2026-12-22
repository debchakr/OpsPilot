package com.cgi.opspilot.platform.registry;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "applications")
public class ApplicationEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(nullable = false, unique = true)
  private String name;

  private String description;
  private String ownerTeam;
  private String runbookUrl;

  @Column(nullable = false, updatable = false)
  private Instant createdAt = Instant.now();

  @Column(nullable = false)
  private String criticality = "MEDIUM";

  @Column(nullable = false)
  private String monitoring = "ACTIVE";

  /** Comma-separated e-mail addresses / channel names that get the approval request. */
  private String notificationTargets;

  public UUID getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public String getOwnerTeam() {
    return ownerTeam;
  }

  public void setOwnerTeam(String ownerTeam) {
    this.ownerTeam = ownerTeam;
  }

  public String getRunbookUrl() {
    return runbookUrl;
  }

  public void setRunbookUrl(String runbookUrl) {
    this.runbookUrl = runbookUrl;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public String getCriticality() {
    return criticality;
  }

  public void setCriticality(String criticality) {
    this.criticality = criticality;
  }

  public String getMonitoring() {
    return monitoring;
  }

  public void setMonitoring(String monitoring) {
    this.monitoring = monitoring;
  }

  public String getNotificationTargets() {
    return notificationTargets;
  }

  public void setNotificationTargets(String notificationTargets) {
    this.notificationTargets = notificationTargets;
  }
}
