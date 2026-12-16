package com.pulsehealth.anomaly.service;

import com.pulsehealth.anomaly.entity.AnomalyResult;
import com.pulsehealth.anomaly.entity.AnomalyStatus;
import com.pulsehealth.anomaly.entity.Severity;
import com.pulsehealth.anomaly.exception.ApiException;
import com.pulsehealth.anomaly.repository.AnomalyRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AnomalyQueryService {
    private final AnomalyRepository repository;

    public AnomalyQueryService(AnomalyRepository repository) {
        this.repository = repository;
    }

    public List<AnomalyResult> byPatient(String patientId) {
        return repository.findByPatient(patientId, 100);
    }

    public AnomalyResult latest(String patientId) {
        return repository.findByPatient(patientId, 1).stream().findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ANOMALY_NOT_FOUND", "No anomalies for patient " + patientId));
    }

    public List<AnomalyResult> critical() {
        return repository.findBySeverity(Severity.CRITICAL.name(), 100);
    }

    public AnomalyResult get(String anomalyId) {
        return repository.findById(anomalyId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ANOMALY_NOT_FOUND", "Anomaly not found: " + anomalyId));
    }

    public AnomalyResult acknowledge(String anomalyId) {
        AnomalyResult a = get(anomalyId);
        if (!AnomalyStatus.NEW.name().equals(a.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE", "Only NEW anomalies can be acknowledged");
        }
        a.setStatus(AnomalyStatus.ACKNOWLEDGED.name());
        repository.update(a);
        return a;
    }

    public AnomalyResult resolve(String anomalyId) {
        AnomalyResult a = get(anomalyId);
        if (AnomalyStatus.RESOLVED.name().equals(a.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE", "Anomaly already resolved");
        }
        a.setStatus(AnomalyStatus.RESOLVED.name());
        repository.update(a);
        return a;
    }

    public List<AnomalyResult> all(int limit) {
        return repository.findAll(Math.min(Math.max(limit, 1), 500));
    }
}
