package com.pulsehealth.anomaly.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.pulsehealth.anomaly.entity.VitalType;

import java.util.EnumMap;
import java.util.Map;

/** Validated reading published by Member 02 to Kinesis. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TelemetryEvent(
        String eventId,
        String readingId,
        String patientId,
        String deviceId,
        String timestamp,
        Double heartRate,
        Double temperature,
        Double spo2,
        Double systolicBP,
        Double diastolicBP) {

    public Map<VitalType, Double> vitals() {
        Map<VitalType, Double> m = new EnumMap<>(VitalType.class);
        if (heartRate != null) m.put(VitalType.HEART_RATE, heartRate);
        if (temperature != null) m.put(VitalType.TEMPERATURE, temperature);
        if (spo2 != null) m.put(VitalType.SPO2, spo2);
        if (systolicBP != null) m.put(VitalType.SYSTOLIC_BP, systolicBP);
        if (diastolicBP != null) m.put(VitalType.DIASTOLIC_BP, diastolicBP);
        return m;
    }
}
