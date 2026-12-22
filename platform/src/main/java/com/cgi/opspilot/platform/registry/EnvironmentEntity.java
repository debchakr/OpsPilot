package com.cgi.opspilot.platform.registry;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "environments")
public class EnvironmentEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(nullable = false)
  private UUID applicationId;

  @Column(nullable = false)
  private String name;

  @Column(nullable = false)
  private String baseUrl;

  @Column(nullable = false)
  private String healthPath = "/actuator/health";

  @Column(nullable = false)
  private String metricsPath = "/actuator/prometheus";

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private DeploymentSource deploymentSource = DeploymentSource.NONE;

  private String secretRef;

  private String logSearch;

  @Column(nullable = false)
  private boolean enabled = true;

  @Column(nullable = false, updatable = false)
  private Instant createdAt = Instant.now();

  /** Name Spring Boot Admin knows this instance by (usually the application name). */
  private String springBootAdminName;

  @Column(nullable = false)
  private String metricName = "logback.events";

  @Column(nullable = false)
  private String metricTag = "level:error";

  /** Errors per reading interval at or above this value confirm an anomaly. */
  @Column(nullable = false)
  private int errorThreshold = 20;

  @Column(nullable = false)
  private int windowSeconds = 300;

  public UUID getId() {
    return id;
  }

  public UUID getApplicationId() {
    return applicationId;
  }

  public void setApplicationId(UUID applicationId) {
    this.applicationId = applicationId;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getBaseUrl() {
    return baseUrl;
  }

  public void setBaseUrl(String baseUrl) {
    this.baseUrl = baseUrl;
  }

  public String getHealthPath() {
    return healthPath;
  }

  public void setHealthPath(String healthPath) {
    this.healthPath = healthPath;
  }

  public String getMetricsPath() {
    return metricsPath;
  }

  public void setMetricsPath(String metricsPath) {
    this.metricsPath = metricsPath;
  }

  public DeploymentSource getDeploymentSource() {
    return deploymentSource;
  }

  public void setDeploymentSource(DeploymentSource deploymentSource) {
    this.deploymentSource = deploymentSource;
  }

  public String getSecretRef() {
    return secretRef;
  }

  public void setSecretRef(String secretRef) {
    this.secretRef = secretRef;
  }

  public String getLogSearch() {
    return logSearch;
  }

  public void setLogSearch(String logSearch) {
    this.logSearch = logSearch;
  }

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public String getSpringBootAdminName() {
    return springBootAdminName;
  }

  public void setSpringBootAdminName(String v) {
    this.springBootAdminName = v;
  }

  public String getMetricName() {
    return metricName;
  }

  public void setMetricName(String v) {
    this.metricName = v;
  }

  public String getMetricTag() {
    return metricTag;
  }

  public void setMetricTag(String v) {
    this.metricTag = v;
  }

  public int getErrorThreshold() {
    return errorThreshold;
  }

  public void setErrorThreshold(int v) {
    this.errorThreshold = v;
  }

  public int getWindowSeconds() {
    return windowSeconds;
  }

  public void setWindowSeconds(int v) {
    this.windowSeconds = v;
  }
}
