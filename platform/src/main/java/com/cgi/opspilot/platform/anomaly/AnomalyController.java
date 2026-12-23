package com.cgi.opspilot.platform.anomaly;

import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/anomalies")
public class AnomalyController {

  private final AnomalyService anomalyService;

  // Current detection state of every application: NORMAL or ANOMALY, last reading and last delta.
  @GetMapping("/anomalyState")
  public List<Map<String, Object>> fetchAnomalyState() {

    return anomalyService.fetchAnomalyState();
  }
}
