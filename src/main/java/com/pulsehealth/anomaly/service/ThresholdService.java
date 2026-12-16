package com.pulsehealth.anomaly.service;

import com.pulsehealth.anomaly.dto.RuleRequest;
import com.pulsehealth.anomaly.entity.ClinicalThreshold;
import com.pulsehealth.anomaly.entity.Severity;
import com.pulsehealth.anomaly.entity.VitalType;
import com.pulsehealth.anomaly.exception.ApiException;
import com.pulsehealth.anomaly.repository.ThresholdRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ThresholdService {
    private final ThresholdRepository repository;
    private final long ttlMillis;

    private volatile List<ClinicalThreshold> cache = List.of();
    private volatile long loadedAt = 0;

    public ThresholdService(ThresholdRepository repository,
                            @Value("${anomaly.rules.cache-ttl-seconds}") long ttlSeconds) {
        this.repository = repository;
        this.ttlMillis = ttlSeconds * 1000;
    }

    /** Hot path: served from an in-memory cache so no DynamoDB call per reading. */
    public List<ClinicalThreshold> activeRules() {
        if (System.currentTimeMillis() - loadedAt > ttlMillis) {
            cache = repository.findAll().stream().filter(r -> Boolean.TRUE.equals(r.getEnabled())).toList();
            loadedAt = System.currentTimeMillis();
        }
        return cache;
    }

    public List<ClinicalThreshold> findAll() {
        return repository.findAll();
    }

    public ClinicalThreshold create(RuleRequest req) {
        validate(req);
        ClinicalThreshold t = new ClinicalThreshold();
        t.setRuleId(UUID.randomUUID().toString());
        t.setVersion(1L);
        apply(t, req);
        repository.save(t);
        invalidate();
        return t;
    }

    public ClinicalThreshold update(String ruleId, RuleRequest req) {
        validate(req);
        ClinicalThreshold t = repository.findById(ruleId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RULE_NOT_FOUND", "Rule not found: " + ruleId));
        t.setVersion((t.getVersion() == null ? 1 : t.getVersion()) + 1);
        apply(t, req);
        repository.save(t);
        invalidate();
        return t;
    }

    private void apply(ClinicalThreshold t, RuleRequest req) {
        t.setVitalType(req.vitalType());
        t.setMinimumValue(req.minimumValue());
        t.setMaximumValue(req.maximumValue());
        t.setSeverity(req.severity());
        t.setEnabled(req.enabled() == null || req.enabled());
        t.setUpdatedAt(Instant.now().toString());
    }

    private void validate(RuleRequest req) {
        try {
            VitalType.valueOf(req.vitalType());
        } catch (IllegalArgumentException e) {
            throw bad("Unknown vitalType. Allowed: HEART_RATE, TEMPERATURE, SPO2, SYSTOLIC_BP, DIASTOLIC_BP");
        }
        Severity sev;
        try {
            sev = Severity.valueOf(req.severity());
        } catch (IllegalArgumentException e) {
            throw bad("Unknown severity. Allowed: WARNING, CRITICAL");
        }
        if (sev == Severity.NORMAL) throw bad("Rules must use WARNING or CRITICAL");
        if (req.minimumValue() == null && req.maximumValue() == null) throw bad("Provide minimumValue and/or maximumValue");
        if (req.minimumValue() != null && req.maximumValue() != null && req.minimumValue() >= req.maximumValue()) {
            throw bad("minimumValue must be lower than maximumValue");
        }
    }

    private ApiException bad(String msg) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RULE", msg);
    }

    private void invalidate() {
        loadedAt = 0;
    }
}
