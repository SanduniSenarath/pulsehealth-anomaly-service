package com.pulsehealth.anomaly.dto;

import com.pulsehealth.anomaly.entity.AnomalyResult;

/** Message published to SQS for Member 04 (critical) and Member 05 (archive). */
public record AnomalyEvent(
        String anomalyId,
        String patientId,
        String readingId,
        String deviceId,
        String severity,
        String anomalyType,
        Double measuredValue,
        String detectedAt,
        String ruleVersion) {

    public static AnomalyEvent from(AnomalyResult r) {
        return new AnomalyEvent(r.getAnomalyId(), r.getPatientId(), r.getReadingId(), r.getDeviceId(),
                r.getSeverity(), r.getAnomalyType(), r.getMeasuredValue(), r.getDetectedAt(), r.getRuleVersion());
    }
}
