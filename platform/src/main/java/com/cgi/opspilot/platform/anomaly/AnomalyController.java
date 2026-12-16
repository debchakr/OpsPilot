package com.cgi.opspilot.platform.anomaly;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/anomalies")
public class AnomalyController {

    private final JdbcTemplate jdbc;

    public AnomalyController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Current detection state of every environment: NORMAL or ANOMALY, last reading and last delta. */
    @GetMapping("/state")
    public List<Map<String, Object>> state() {
        return jdbc.queryForList("SELECT s.environment_id, a.name AS application, e.name AS environment, "
                + "s.status, s.last_value, s.last_delta, s.last_at, e.error_threshold "
                + "FROM anomaly_state s JOIN environments e ON e.id = s.environment_id "
                + "JOIN applications a ON a.id = e.application_id ORDER BY a.name, e.name");
    }
}
