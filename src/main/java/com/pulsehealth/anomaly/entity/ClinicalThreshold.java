package com.pulsehealth.anomaly.entity;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;

/**
 * DynamoDB table: ClinicalThresholds.
 * A rule triggers when value &lt; minimumValue OR value &gt; maximumValue (null bound = not checked).
 */
@DynamoDbBean
public class ClinicalThreshold {
    private String ruleId;
    private String vitalType;
    private Double minimumValue;
    private Double maximumValue;
    private String severity;
    private Boolean enabled;
    private Long version;
    private String updatedAt;

    @DynamoDbPartitionKey
    public String getRuleId() { return ruleId; }
    public void setRuleId(String ruleId) { this.ruleId = ruleId; }

    public String getVitalType() { return vitalType; }
    public void setVitalType(String vitalType) { this.vitalType = vitalType; }

    public Double getMinimumValue() { return minimumValue; }
    public void setMinimumValue(Double minimumValue) { this.minimumValue = minimumValue; }

    public Double getMaximumValue() { return maximumValue; }
    public void setMaximumValue(Double maximumValue) { this.maximumValue = maximumValue; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }

    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
