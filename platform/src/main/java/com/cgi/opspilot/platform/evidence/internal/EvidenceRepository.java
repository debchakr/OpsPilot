package com.cgi.opspilot.platform.evidence.internal;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class EvidenceRepository {

    private final JdbcTemplate jdbcTemplate;

    void insert(UUID incidentId, String source, String status, int groupCount, String summary,
                Instant windowFrom, Instant windowTo) {
        jdbcTemplate.update("INSERT INTO evidence_records (id, incident_id, source, status, group_count, summary, "
                        + "window_from, window_to) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), incidentId, source, status, groupCount, summary,
                Timestamp.from(windowFrom), Timestamp.from(windowTo));
    }

    int deleteOlderThan(int retentionDays) {
        return jdbcTemplate.update("DELETE FROM evidence_records WHERE collected_at < now() - make_interval(days => ?)", retentionDays);
    }
}
