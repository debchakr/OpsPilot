package com.cgi.opspilot.platform.anomaly;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/anomalies")
public class AnomalyController {

    private final AnomalyStateRepository anomalyStates;

    /** Current detection state of every environment. */
    @GetMapping("/state")
    public List<AnomalyStateView> state() {
        return anomalyStates.findAllStateViews();
    }
}