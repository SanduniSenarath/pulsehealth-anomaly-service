package com.pulsehealth.anomaly.service;

import com.pulsehealth.anomaly.dto.TelemetryEvent;
import com.pulsehealth.anomaly.entity.AnomalyResult;
import com.pulsehealth.anomaly.entity.AnomalyStatus;
import com.pulsehealth.anomaly.entity.ClinicalThreshold;
import com.pulsehealth.anomaly.entity.Severity;
import com.pulsehealth.anomaly.entity.VitalType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Pure logic (no AWS calls) so it is fast and easy to unit test. */
@Service
public class RuleEvaluationService {
    private static final Logger log = LoggerFactory.getLogger(RuleEvaluationService.class);

    /** Returns one result per abnormal vital - the highest severity rule that was violated. */
    public List<AnomalyResult> evaluate(TelemetryEvent event, Collection<ClinicalThreshold> rules, Instant now) {
        Map<VitalType, Double> vitals = event.vitals();
        Map<VitalType, ClinicalThreshold> worst = new EnumMap<>(VitalType.class);

        for (ClinicalThreshold rule : rules) {
            if (!Boolean.TRUE.equals(rule.getEnabled())) continue;
            VitalType vt;
            Severity sev;
            try {
                vt = VitalType.valueOf(rule.getVitalType());
                sev = Severity.valueOf(rule.getSeverity());
            } catch (IllegalArgumentException | NullPointerException e) {
                log.warn("Skipping invalid rule {}", rule.getRuleId());
                continue;
            }
            Double value = vitals.get(vt);
            if (value == null || sev == Severity.NORMAL || !violates(rule, value)) continue;

            ClinicalThreshold current = worst.get(vt);
            if (current == null || sev.ordinal() > Severity.valueOf(current.getSeverity()).ordinal()) {
                worst.put(vt, rule);
            }
        }

        return worst.entrySet().stream().map(en -> toResult(event, en.getKey(), en.getValue(), vitals.get(en.getKey()), now)).toList();
    }

    private boolean violates(ClinicalThreshold r, double v) {
        return (r.getMinimumValue() != null && v < r.getMinimumValue())
                || (r.getMaximumValue() != null && v > r.getMaximumValue());
    }

    private AnomalyResult toResult(TelemetryEvent e, VitalType vt, ClinicalThreshold rule, double value, Instant now) {
        boolean low = rule.getMinimumValue() != null && value < rule.getMinimumValue();
        AnomalyResult r = new AnomalyResult();
        // deterministic id => the same reading + vital can never create two anomalies (idempotent on redelivery)
        String seed = (e.readingId() != null ? e.readingId() : e.eventId()) + "|" + vt;
        r.setAnomalyId(e.readingId() == null && e.eventId() == null
                ? UUID.randomUUID().toString()
                : UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8)).toString());
        r.setPatientId(e.patientId());
        r.setReadingId(e.readingId());
        r.setDeviceId(e.deviceId());
        r.setAnomalyType((low ? "LOW_" : "HIGH_") + vt.name());
        r.setMeasuredValue(value);
        r.setSeverity(rule.getSeverity());
        r.setDetectedAt(now.toString());
        r.setRuleId(rule.getRuleId());
        r.setRuleVersion("v" + (rule.getVersion() == null ? 1 : rule.getVersion()));
        r.setStatus(AnomalyStatus.NEW.name());
        return r;
    }
}
