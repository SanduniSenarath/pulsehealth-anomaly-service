package com.pulsehealth.anomaly.dto;

import jakarta.validation.constraints.NotBlank;

public record RuleRequest(
        @NotBlank String vitalType,
        Double minimumValue,
        Double maximumValue,
        @NotBlank String severity,
        Boolean enabled) {
}
