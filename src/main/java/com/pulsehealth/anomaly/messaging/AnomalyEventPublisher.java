package com.pulsehealth.anomaly.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsehealth.anomaly.dto.AnomalyEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AnomalyEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(AnomalyEventPublisher.class);

    private final SqsClient sqs;
    private final ObjectMapper mapper;
    private final String criticalQueue;
    private final String archiveQueue;
    private final boolean archiveEnabled;
    private final Map<String, String> urlCache = new ConcurrentHashMap<>();

    public AnomalyEventPublisher(SqsClient sqs, ObjectMapper mapper,
                                 @Value("${anomaly.queues.critical-name}") String criticalQueue,
                                 @Value("${anomaly.queues.archive-name}") String archiveQueue,
                                 @Value("${anomaly.queues.archive-enabled}") boolean archiveEnabled) {
        this.sqs = sqs;
        this.mapper = mapper;
        this.criticalQueue = criticalQueue;
        this.archiveQueue = archiveQueue;
        this.archiveEnabled = archiveEnabled;
    }

    /** Member 04 consumes this queue. A failure here is rethrown so it is never silently lost. */
    public void publishCritical(AnomalyEvent event) {
        send(criticalQueue, event);
        log.info("Published CRITICAL anomaly {} for patient {}", event.anomalyId(), event.patientId());
    }

    /** Member 05 consumes this queue for long-term audit storage. Best effort - must not block alerting. */
    public void publishArchive(AnomalyEvent event) {
        if (!archiveEnabled) return;
        try {
            send(archiveQueue, event);
        } catch (RuntimeException e) {
            log.error("Failed to publish anomaly {} to archive queue", event.anomalyId(), e);
        }
    }

    private void send(String queueName, AnomalyEvent event) {
        try {
            sqs.sendMessage(SendMessageRequest.builder()
                    .queueUrl(queueUrl(queueName))
                    .messageBody(mapper.writeValueAsString(event))
                    .build());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise anomaly event", e);
        }
    }

    private String queueUrl(String name) {
        return urlCache.computeIfAbsent(name,
                n -> sqs.getQueueUrl(GetQueueUrlRequest.builder().queueName(n).build()).queueUrl());
    }
}
