package com.cgi.opspilot.platform.appdatasource;

import com.cgi.opspilot.platform.common.ErrorStats;
import com.cgi.opspilot.platform.registry.ApplicationDetails;

import java.time.Duration;

public interface AppDataSourceConnector {

    public String getAppName();

    ErrorStats fetch(ApplicationDetails app, Duration window);

}
