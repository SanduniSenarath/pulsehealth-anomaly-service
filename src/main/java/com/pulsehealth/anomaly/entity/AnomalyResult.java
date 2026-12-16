package com.pulsehealth.anomaly.entity;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.*;

/** DynamoDB table: AnomalyResults */
@DynamoDbBean
public class AnomalyResult {
    public static final String PATIENT_INDEX = "patientId-detectedAt-index";
    public static final String SEVERITY_INDEX = "severity-detectedAt-index";

    private String anomalyId;
    private String patientId;
    private String readingId;
    private String deviceId;
    private String anomalyType;
    private Double measuredValue;
    private String severity;
    private String detectedAt;
    private String ruleVersion;
    private String ruleId;
    private String status;

    @DynamoDbPartitionKey
    public String getAnomalyId() { return anomalyId; }
    public void setAnomalyId(String anomalyId) { this.anomalyId = anomalyId; }

    @DynamoDbSecondaryPartitionKey(indexNames = PATIENT_INDEX)
    public String getPatientId() { return patientId; }
    public void setPatientId(String patientId) { this.patientId = patientId; }

    public String getReadingId() { return readingId; }
    public void setReadingId(String readingId) { this.readingId = readingId; }

    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    public String getAnomalyType() { return anomalyType; }
    public void setAnomalyType(String anomalyType) { this.anomalyType = anomalyType; }

    public Double getMeasuredValue() { return measuredValue; }
    public void setMeasuredValue(Double measuredValue) { this.measuredValue = measuredValue; }

    @DynamoDbSecondaryPartitionKey(indexNames = SEVERITY_INDEX)
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    @DynamoDbSecondarySortKey(indexNames = {PATIENT_INDEX, SEVERITY_INDEX})
    public String getDetectedAt() { return detectedAt; }
    public void setDetectedAt(String detectedAt) { this.detectedAt = detectedAt; }

    public String getRuleVersion() { return ruleVersion; }
    public void setRuleVersion(String ruleVersion) { this.ruleVersion = ruleVersion; }

    public String getRuleId() { return ruleId; }
    public void setRuleId(String ruleId) { this.ruleId = ruleId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
