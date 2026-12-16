package com.pulsehealth.anomaly.service;

import com.pulsehealth.anomaly.dto.AnomalyEvent;
import com.pulsehealth.anomaly.dto.TelemetryEvent;
import com.pulsehealth.anomaly.entity.AnomalyResult;
import com.pulsehealth.anomaly.entity.Severity;
import com.pulsehealth.anomaly.messaging.AnomalyEventPublisher;
import com.pulsehealth.anomaly.repository.AnomalyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

/** Receive validated reading -> evaluate -> save -> publish critical (Member 04) + archive (Member 05). */
@Service
public class AnomalyDetectionService {
    private static final Logger log = LoggerFactory.getLogger(AnomalyDetectionService.class);

    private final ThresholdService thresholds;
    private final RuleEvaluationService evaluator;
    private final AnomalyRepository repository;
    private final AnomalyEventPublisher publisher;

    public AnomalyDetectionService(ThresholdService thresholds, RuleEvaluationService evaluator,
                                   AnomalyRepository repository, AnomalyEventPublisher publisher) {
        this.thresholds = thresholds;
        this.evaluator = evaluator;
        this.repository = repository;
        this.publisher = publisher;
    }

    public void process(TelemetryEvent event) {
        if (event == null || event.patientId() == null) {
            log.warn("Ignoring telemetry event without patientId");
            return;
        }
        long start = System.nanoTime();
        List<AnomalyResult> results = evaluator.evaluate(event, thresholds.activeRules(), Instant.now());

        for (AnomalyResult r : results) {
            if (!repository.saveIfNew(r)) {
                log.debug("Duplicate anomaly {} ignored", r.getAnomalyId());
                continue;
            }
            AnomalyEvent msg = AnomalyEvent.from(r);
            if (Severity.CRITICAL.name().equals(r.getSeverity())) {
                publisher.publishCritical(msg);
            }
            publisher.publishArchive(msg);
        }
        long ms = (System.nanoTime() - start) / 1_000_000;
        // This is the number to show for the "< 1 second" requirement (also ship it to CloudWatch).
        log.info("processed reading={} patient={} anomalies={} latencyMs={}",
                event.readingId(), event.patientId(), results.size(), ms);
    }
}
