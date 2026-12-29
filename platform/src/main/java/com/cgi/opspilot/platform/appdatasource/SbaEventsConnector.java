package com.cgi.opspilot.platform.appdatasource;

import com.cgi.opspilot.platform.common.ErrorStats;
import com.cgi.opspilot.platform.common.OpsPilotConstants;
import com.cgi.opspilot.platform.registry.ApplicationDetails;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;

public class SbaEventsConnector  implements AppDataSourceConnector {

    @Override
    public String getAppSourceName() {
        return OpsPilotConstants.SBA_EVENT_CONNECTOR_NAME;
    }

    @Override
    public ErrorStats fetch(ApplicationDetails app, Duration window) {
        Instant since = Instant.now().minus(window);
       // long count = events.errorDeltaSince(app.name(), since);
        return new ErrorStats(getAppSourceName(), 10, new ArrayList<>());

    }
}
