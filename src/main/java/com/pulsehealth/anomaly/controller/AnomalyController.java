package com.pulsehealth.anomaly.controller;

import com.pulsehealth.anomaly.dto.ApiResponse;
import com.pulsehealth.anomaly.dto.RuleRequest;
import com.pulsehealth.anomaly.entity.AnomalyResult;
import com.pulsehealth.anomaly.entity.ClinicalThreshold;
import com.pulsehealth.anomaly.service.AnomalyQueryService;
import com.pulsehealth.anomaly.service.ThresholdService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/anomalies")
public class AnomalyController {
    private final AnomalyQueryService anomalies;
    private final ThresholdService thresholds;

    public AnomalyController(AnomalyQueryService anomalies, ThresholdService thresholds) {
        this.anomalies = anomalies;
        this.thresholds = thresholds;
    }

    @GetMapping("/patients/{patientId}")
    public ApiResponse<List<AnomalyResult>> byPatient(@PathVariable String patientId) {
        return ApiResponse.ok("Anomalies retrieved", anomalies.byPatient(patientId));
    }

    @GetMapping("/patients/{patientId}/latest")
    public ApiResponse<AnomalyResult> latest(@PathVariable String patientId) {
        return ApiResponse.ok("Latest anomaly retrieved", anomalies.latest(patientId));
    }

    @GetMapping("/critical")
    public ApiResponse<List<AnomalyResult>> critical() {
        return ApiResponse.ok("Critical anomalies retrieved", anomalies.critical());
    }

    @GetMapping("/{anomalyId}")
    public ApiResponse<AnomalyResult> get(@PathVariable String anomalyId) {
        return ApiResponse.ok("Anomaly retrieved", anomalies.get(anomalyId));
    }

    @PutMapping("/{anomalyId}/acknowledge")
    public ApiResponse<AnomalyResult> acknowledge(@PathVariable String anomalyId) {
        return ApiResponse.ok("Anomaly acknowledged", anomalies.acknowledge(anomalyId));
    }

    @PutMapping("/{anomalyId}/resolve")
    public ApiResponse<AnomalyResult> resolve(@PathVariable String anomalyId) {
        return ApiResponse.ok("Anomaly resolved", anomalies.resolve(anomalyId));
    }

    @GetMapping
    public ApiResponse<List<AnomalyResult>> all(@RequestParam(defaultValue = "100") int limit) {
        return ApiResponse.ok("All anomalies retrieved", anomalies.all(limit));
    }


    // ---- clinical threshold rules (restrict to ADMIN once JWT/RBAC is added) ----

    @PostMapping("/rules")
    public ResponseEntity<ApiResponse<ClinicalThreshold>> addRule(@Valid @RequestBody RuleRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Rule created", thresholds.create(req)));
    }

    @GetMapping("/rules")
    public ApiResponse<List<ClinicalThreshold>> rules() {
        return ApiResponse.ok("Rules retrieved", thresholds.findAll());
    }

    @PutMapping("/rules/{ruleId}")
    public ApiResponse<ClinicalThreshold> updateRule(@PathVariable String ruleId, @Valid @RequestBody RuleRequest req) {
        return ApiResponse.ok("Rule updated", thresholds.update(ruleId, req));
    }
}
