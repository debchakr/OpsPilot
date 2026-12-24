package com.cgi.opspilot.platform.anomaly;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/anomalies")
public class AnomalyController {

    private final JdbcTemplate jdbc;

    /** Current detection state of every application: NORMAL or ANOMALY, last reading and last delta. */
    @GetMapping("/state")
    public List<Map<String, Object>> state() {
        return jdbc.queryForList("SELECT s.application_id, a.name AS application, "
                + "s.status, s.last_value, s.last_delta, s.last_at, a.error_threshold "
                + "FROM anomaly_state s JOIN applications a ON a.id = s.application_id ORDER BY a.name");
    }
}
