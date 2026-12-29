package com.cgi.opspilot.platform.appdatasource;

import com.cgi.opspilot.platform.common.ErrorLogData;
import com.cgi.opspilot.platform.common.ErrorStats;
import com.cgi.opspilot.platform.common.OpsPilotConstants;
import com.cgi.opspilot.platform.registry.ApplicationDetails;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class SbaEventsConnector  implements AppDataSourceConnector {

    @Override
    public String getAppName() {
        return OpsPilotConstants.SBA_EVENT_CONNECTOR_NAME;
    }

    @Override
    public ErrorStats fetch(ApplicationDetails app, Duration window) {
        Instant since = Instant.now().minus(window);
       // long count = events.errorDeltaSince(app.name(), since);
        return new ErrorStats(getAppName(), 10, new ArrayList<>());

    }
}
