package com.pulsehealth.anomaly.service;

import com.pulsehealth.anomaly.dto.TelemetryEvent;
import com.pulsehealth.anomaly.entity.AnomalyResult;
import com.pulsehealth.anomaly.entity.ClinicalThreshold;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RuleEvaluationServiceTest {

    private final RuleEvaluationService service = new RuleEvaluationService();

    private ClinicalThreshold rule(String vital, Double min, Double max, String severity) {
        ClinicalThreshold t = new ClinicalThreshold();
        t.setRuleId(vital + severity);
        t.setVitalType(vital);
        t.setMinimumValue(min);
        t.setMaximumValue(max);
        t.setSeverity(severity);
        t.setEnabled(true);
        t.setVersion(1L);
        return t;
    }

    private TelemetryEvent event(Double hr, Double spo2) {
        return new TelemetryEvent("EVT1", "READ1", "P001", "DEV001", "2026-12-11T10:30:00Z", hr, 37.0, spo2, 120.0, 80.0);
    }

    private final List<ClinicalThreshold> rules = List.of(
            rule("SPO2", 94.0, null, "WARNING"),
            rule("SPO2", 90.0, null, "CRITICAL"),
            rule("HEART_RATE", 50.0, 120.0, "WARNING"));

    @Test
    void normalReadingProducesNoAnomaly() {
        assertTrue(service.evaluate(event(75.0, 98.0), rules, Instant.now()).isEmpty());
    }

    @Test
    void lowSpo2IsCriticalNotWarning() {
        List<AnomalyResult> r = service.evaluate(event(75.0, 88.0), rules, Instant.now());
        assertEquals(1, r.size());
        assertEquals("CRITICAL", r.get(0).getSeverity());
        assertEquals("LOW_SPO2", r.get(0).getAnomalyType());
        assertEquals("NEW", r.get(0).getStatus());
    }

    @Test
    void highHeartRateIsWarning() {
        List<AnomalyResult> r = service.evaluate(event(130.0, 98.0), rules, Instant.now());
        assertEquals("WARNING", r.get(0).getSeverity());
        assertEquals("HIGH_HEART_RATE", r.get(0).getAnomalyType());
    }

    @Test
    void sameReadingGivesSameAnomalyId() {
        String a = service.evaluate(event(75.0, 88.0), rules, Instant.now()).get(0).getAnomalyId();
        String b = service.evaluate(event(75.0, 88.0), rules, Instant.now()).get(0).getAnomalyId();
        assertEquals(a, b);
    }

    @Test
    void disabledRuleIsIgnored() {
        ClinicalThreshold off = rule("SPO2", 90.0, null, "CRITICAL");
        off.setEnabled(false);
        assertTrue(service.evaluate(event(75.0, 80.0), List.of(off), Instant.now()).isEmpty());
    }
}
