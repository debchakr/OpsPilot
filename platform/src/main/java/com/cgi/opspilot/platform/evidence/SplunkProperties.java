package com.cgi.opspilot.platform.evidence;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "opspilot.splunk")
public class SplunkProperties {

  private boolean enabled = true;
  private String baseUrl = "https://localhost:8089";
  private String username = "admin";
  private String password = "";
  private String index = "main";
  private int maxGroups = 20;
  private boolean insecureTls = false;

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public String getBaseUrl() {
    return baseUrl;
  }

  public void setBaseUrl(String baseUrl) {
    this.baseUrl = baseUrl;
  }

  public String getUsername() {
    return username;
  }

  public void setUsername(String username) {
    this.username = username;
  }

  public String getPassword() {
    return password;
  }

  public void setPassword(String password) {
    this.password = password;
  }

  public String getIndex() {
    return index;
  }

  public void setIndex(String index) {
    this.index = index;
  }

  public int getMaxGroups() {
    return maxGroups;
  }

  public void setMaxGroups(int maxGroups) {
    this.maxGroups = maxGroups;
  }

  public boolean isInsecureTls() {
    return insecureTls;
  }

  public void setInsecureTls(boolean insecureTls) {
    this.insecureTls = insecureTls;
  }
}
