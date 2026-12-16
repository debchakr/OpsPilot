package com.cgi.opspilot.platform.investigation;

public interface LlmClient {

    String chatJson(String system, String user);

    String modelName();
}