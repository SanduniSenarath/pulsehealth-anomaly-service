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
import software.amazon.awssdk.services.kinesis.KinesisClient;
import software.amazon.awssdk.services.kinesis.model.GetRecordsRequest;
import software.amazon.awssdk.services.kinesis.model.GetRecordsResponse;
import software.amazon.awssdk.services.kinesis.model.GetShardIteratorRequest;
import software.amazon.awssdk.services.kinesis.model.ListShardsRequest;
import software.amazon.awssdk.services.kinesis.model.Record;
import software.amazon.awssdk.services.kinesis.model.Shard;
import software.amazon.awssdk.services.kinesis.model.ShardIteratorType;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Simple polling consumer (one thread per shard) using the plain Kinesis SDK.
 * Good enough for the assignment; production would use the Kinesis Client Library (KCL) for
 * checkpointing and multi-instance shard leasing.
 */
@Component
//@ConditionalOnProperty(name = "anomaly.kinesis.enabled", havingValue = "true", matchIfMissing = true)
@ConditionalOnProperty(name = "anomaly.input.mode", havingValue = "kinesis", matchIfMissing = true)
public class KinesisTelemetryConsumer {
    private static final Logger log = LoggerFactory.getLogger(KinesisTelemetryConsumer.class);

    private final KinesisClient kinesis;
    private final AnomalyDetectionService detection;
    private final ObjectMapper mapper;
    private final String stream;
    private final ShardIteratorType startPosition;
    private final long pollMs;

    private volatile boolean running = true;
    private ExecutorService executor;

    public KinesisTelemetryConsumer(KinesisClient kinesis, AnomalyDetectionService detection, ObjectMapper mapper,
                                    @Value("${anomaly.kinesis.stream-name}") String stream,
                                    @Value("${anomaly.kinesis.start-position}") String startPosition,
                                    @Value("${anomaly.kinesis.poll-interval-ms}") long pollMs) {
        this.kinesis = kinesis;
        this.detection = detection;
        this.mapper = mapper;
        this.stream = stream;
        this.startPosition = ShardIteratorType.valueOf(startPosition);
        this.pollMs = pollMs;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        List<Shard> shards = kinesis.listShards(ListShardsRequest.builder().streamName(stream).build()).shards();
        executor = Executors.newFixedThreadPool(Math.max(1, shards.size()));
        log.info("Consuming Kinesis stream {} ({} shards)", stream, shards.size());
        for (Shard s : shards) {
            executor.submit(() -> pollShard(s.shardId()));
        }
    }

    private void pollShard(String shardId) {
        String lastSequence = null;
        String iterator = null;
        while (running) {
            try {
                if (iterator == null) iterator = iterator(shardId, lastSequence);
                GetRecordsResponse resp = kinesis.getRecords(GetRecordsRequest.builder().shardIterator(iterator).limit(100).build());
                for (Record rec : resp.records()) {
                    handle(rec);
                    lastSequence = rec.sequenceNumber();
                }
                iterator = resp.nextShardIterator();
                if (resp.records().isEmpty()) Thread.sleep(pollMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                log.error("Kinesis polling error on {}, retrying", shardId, e);
                iterator = null; // re-create the iterator from the last processed record
                sleepQuietly(2000);
            }
        }
    }

    private String iterator(String shardId, String lastSequence) {
        GetShardIteratorRequest.Builder b = GetShardIteratorRequest.builder().streamName(stream).shardId(shardId);
        if (lastSequence != null) {
            b.shardIteratorType(ShardIteratorType.AFTER_SEQUENCE_NUMBER).startingSequenceNumber(lastSequence);
        } else {
            b.shardIteratorType(startPosition);
        }
        return kinesis.getShardIterator(b.build()).shardIterator();
    }

    private void handle(Record rec) {
        try {
            TelemetryEvent event = mapper.readValue(rec.data().asUtf8String(), TelemetryEvent.class);
            detection.process(event);
        } catch (Exception e) {
            // one bad record must not stop the shard; in production send it to a dead-letter queue
            log.error("Failed to process record {}", rec.sequenceNumber(), e);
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
