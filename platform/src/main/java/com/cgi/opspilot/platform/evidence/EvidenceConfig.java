package com.cgi.opspilot.platform.evidence;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(SplunkProperties.class)
class EvidenceConfig {
}
