package com.cgi.opspilot.platform.investigation;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "opspilot.investigation")
public class InvestigationProperties {

  private boolean enabled = true;
  private String url = "http://localhost:11434";
  private String model = "llama3.2:3b";
  private int timeoutSeconds = 180;
  private int maxEvidenceChars = 6000;
  private String triggerSource = "splunk";
  private int knowledgeTopK = 3;
  private double minKnowledgeScore = 0.45;

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public String getUrl() {
    return url;
  }

  public void setUrl(String url) {
    this.url = url;
  }

  public String getModel() {
    return model;
  }

  public void setModel(String model) {
    this.model = model;
  }

  public int getTimeoutSeconds() {
    return timeoutSeconds;
  }

  public void setTimeoutSeconds(int timeoutSeconds) {
    this.timeoutSeconds = timeoutSeconds;
  }

  public int getMaxEvidenceChars() {
    return maxEvidenceChars;
  }

  public void setMaxEvidenceChars(int maxEvidenceChars) {
    this.maxEvidenceChars = maxEvidenceChars;
  }

  public String getTriggerSource() {
    return triggerSource;
  }

  public void setTriggerSource(String triggerSource) {
    this.triggerSource = triggerSource;
  }

  public int getKnowledgeTopK() {
    return knowledgeTopK;
  }

  public void setKnowledgeTopK(int knowledgeTopK) {
    this.knowledgeTopK = knowledgeTopK;
  }

  public double getMinKnowledgeScore() {
    return minKnowledgeScore;
  }

  public void setMinKnowledgeScore(double minKnowledgeScore) {
    this.minKnowledgeScore = minKnowledgeScore;
  }
}
