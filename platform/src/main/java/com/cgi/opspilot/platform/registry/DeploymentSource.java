package com.cgi.opspilot.platform.registry;

/** Where deployment events for an environment come from (adapters arrive in Step 5). */
public enum DeploymentSource {
  NONE,
  AZURE_DEVOPS,
  CLOUD_FOUNDRY
}
