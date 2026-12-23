package com.cgi.opspilot.platform;

import lombok.NoArgsConstructor;

@NoArgsConstructor
public class OpspilotConstants {

  public static final String APP_NAME = "opspilot-notification-module";

  public static final String EVIDENCE_STATUS_SKIPPED = "SKIPPED";
  public static final String EVIDENCE_STATUS_OK = "OK";
  public static final String EVIDENCE_STATUS_FAILED = "FAILED";
  public static final String INCIDENT_RECOVERED = "RECOVERED";

  public static final String INVESTIGATION_STATUS_SKIPPED = "SKIPPED";
    public static final String INVESTIGATION_STATUS_COMPLETED = "COMPLETED";
    public static final String INVESTIGATION_STATUS_FAILED = "FAILED";

  public static final String ANOMALY_TYPE = "ERROR_SPIKE";
  public static final String ANOMALY_STATUS_NORMAL = "NORMAL";
  public static final String ANOMALY_STATUS_ANOMALY = "ANOMALY";
}
