package com.pulsehealth.anomaly.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsehealth.anomaly.dto.TelemetryEvent;
import com.pulsehealth.anomaly.service.AnomalyDetectionService;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageResponse;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Alternative input: reads telemetry JSON from an SQS queue (INPUT_MODE=sqs).
 * Cheaper to test with than a Kinesis stream. Long polling returns as soon as a message arrives.
 */
@Component
@ConditionalOnProperty(name = "anomaly.input.mode", havingValue = "sqs")
public class SqsTelemetryConsumer {
    private static final Logger log = LoggerFactory.getLogger(SqsTelemetryConsumer.class);

    private final SqsClient sqs;
    private final AnomalyDetectionService detection;
    private final ObjectMapper mapper;
    private final String queueName;

    private volatile boolean running = true;
    private ExecutorService executor;
    private String queueUrl;

    public SqsTelemetryConsumer(SqsClient sqs, AnomalyDetectionService detection, ObjectMapper mapper,
                                @Value("${anomaly.input.queue-name}") String queueName) {
        this.sqs = sqs;
        this.detection = detection;
        this.mapper = mapper;
        this.queueName = queueName;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        queueUrl = sqs.getQueueUrl(GetQueueUrlRequest.builder().queueName(queueName).build()).queueUrl();
        log.info("Consuming telemetry from SQS queue {}", queueName);
        executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "sqs-telemetry-consumer");
            t.setDaemon(true);
            return t;
        });
        executor.submit(this::poll);
    }

    private void poll() {
        while (running) {
            try {
                ReceiveMessageResponse resp = sqs.receiveMessage(ReceiveMessageRequest.builder()
                        .queueUrl(queueUrl)
                        .maxNumberOfMessages(10)
                        .waitTimeSeconds(20)
                        .build());
                for (Message m : resp.messages()) {
                    if (handle(m)) {
                        sqs.deleteMessage(DeleteMessageRequest.builder()
                                .queueUrl(queueUrl).receiptHandle(m.receiptHandle()).build());
                    }
                }
            } catch (Exception e) {
                log.error("SQS polling error, retrying", e);
                sleepQuietly(2000);
            }
        }
    }

    /** Returns true when the message should be deleted. */
    private boolean handle(Message m) {
        TelemetryEvent event;
        try {
            event = mapper.readValue(m.body(), TelemetryEvent.class);
        } catch (Exception e) {
            log.error("Dropping unreadable message {}", m.messageId(), e);
            return true;   // bad JSON will never succeed, so remove it
        }
        try {
            detection.process(event);
            return true;
        } catch (Exception e) {
            log.error("Processing failed for message {}, it will be retried", m.messageId(), e);
            return false;  // keep it: SQS makes it visible again after the visibility timeout
        }
    }

    private void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @PreDestroy
    public void stop() {
        running = false;
        if (executor != null) executor.shutdownNow();
    }
}