package com.pulsehealth.anomaly.config;

import com.pulsehealth.anomaly.entity.AnomalyResult;
import com.pulsehealth.anomaly.entity.ClinicalThreshold;
import com.pulsehealth.anomaly.repository.ThresholdRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.enhanced.dynamodb.model.CreateTableEnhancedRequest;
import software.amazon.awssdk.enhanced.dynamodb.model.EnhancedGlobalSecondaryIndex;
import software.amazon.awssdk.services.dynamodb.model.ProjectionType;
import software.amazon.awssdk.services.dynamodb.model.ProvisionedThroughput;
import software.amazon.awssdk.services.dynamodb.model.ResourceNotFoundException;
import software.amazon.awssdk.services.kinesis.KinesisClient;
import software.amazon.awssdk.services.kinesis.model.CreateStreamRequest;
import software.amazon.awssdk.services.kinesis.model.DescribeStreamRequest;
import software.amazon.awssdk.services.kinesis.model.ResourceInUseException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.CreateQueueRequest;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Local-dev helper. In real AWS create the tables, stream and queues with IaC / console
 * and keep auto-create-tables=false.
 * The seeded thresholds are ILLUSTRATIVE ONLY - real values must be approved by medical professionals.
 */
@Component
public class DataInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final DynamoDbEnhancedClient enhanced;
    private final ThresholdRepository thresholds;
    private final KinesisClient kinesis;
    private final SqsClient sqs;

    @Value("${anomaly.aws.auto-create-tables}") private boolean autoCreate;
    @Value("${anomaly.rules.seed-defaults}") private boolean seedDefaults;
    @Value("${anomaly.tables.anomalies}") private String anomalyTable;
    @Value("${anomaly.tables.thresholds}") private String thresholdTable;
    @Value("${anomaly.kinesis.stream-name}") private String streamName;
    @Value("${anomaly.queues.critical-name}") private String criticalQueue;
    @Value("${anomaly.queues.archive-name}") private String archiveQueue;

    @Value("${anomaly.input.mode}") private String inputMode;
    @Value("${anomaly.input.queue-name}") private String inputQueue;

    public DataInitializer(DynamoDbEnhancedClient enhanced, ThresholdRepository thresholds,
                           KinesisClient kinesis, SqsClient sqs) {
        this.enhanced = enhanced;
        this.thresholds = thresholds;
        this.kinesis = kinesis;
        this.sqs = sqs;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (autoCreate) {
            createAnomalyTable();
            createIfMissing(enhanced.table(thresholdTable, TableSchema.fromBean(ClinicalThreshold.class)), null);
            createStreamAndQueues();
        }
        if (seedDefaults && thresholds.findAll().isEmpty()) {
            seed();
        }
    }

    private void createAnomalyTable() {
        DynamoDbTable<AnomalyResult> table = enhanced.table(anomalyTable, TableSchema.fromBean(AnomalyResult.class));
        List<EnhancedGlobalSecondaryIndex> gsis = List.of(gsi(AnomalyResult.PATIENT_INDEX), gsi(AnomalyResult.SEVERITY_INDEX));
        createIfMissing(table, gsis);
    }

    private EnhancedGlobalSecondaryIndex gsi(String name) {
        return EnhancedGlobalSecondaryIndex.builder()
                .indexName(name)
                .projection(p -> p.projectionType(ProjectionType.ALL))
                .provisionedThroughput(throughput())
                .build();
    }

    private ProvisionedThroughput throughput() {
        return ProvisionedThroughput.builder().readCapacityUnits(5L).writeCapacityUnits(5L).build();
    }

    private <T> void createIfMissing(DynamoDbTable<T> table, List<EnhancedGlobalSecondaryIndex> gsis) {
        try {
            table.describeTable();
        } catch (ResourceNotFoundException e) {
            CreateTableEnhancedRequest.Builder b = CreateTableEnhancedRequest.builder().provisionedThroughput(throughput());
            if (gsis != null) b.globalSecondaryIndices(gsis);
            table.createTable(b.build());
            log.info("Created DynamoDB table {}", table.tableName());
        }
    }

//    /** Local testing only: create the Kinesis stream (Member 02's input) and the two SQS queues we publish to. */
//    private void createStreamAndQueues() {
//        try {
//            kinesis.createStream(CreateStreamRequest.builder().streamName(streamName).shardCount(1).build());
//            log.info("Created Kinesis stream {}", streamName);
//        } catch (ResourceInUseException e) {
//            log.info("Kinesis stream {} already exists", streamName);
//        }
//        // wait until the stream is ACTIVE so the consumer can list its shards
//        kinesis.waiter().waitUntilStreamExists(DescribeStreamRequest.builder().streamName(streamName).build());
//
//        // createQueue is idempotent: returns the existing queue if it already exists
//        sqs.createQueue(CreateQueueRequest.builder().queueName(criticalQueue).build());
//        sqs.createQueue(CreateQueueRequest.builder().queueName(archiveQueue).build());
//        log.info("SQS queues ready: {}, {}", criticalQueue, archiveQueue);
//    }

    private void createStreamAndQueues() {
        if ("sqs".equalsIgnoreCase(inputMode)) {
            sqs.createQueue(CreateQueueRequest.builder().queueName(inputQueue).build());
        } else {
            try {
                kinesis.createStream(CreateStreamRequest.builder().streamName(streamName).shardCount(1).build());
                log.info("Created Kinesis stream {}", streamName);
            } catch (ResourceInUseException e) {
                log.info("Kinesis stream {} already exists", streamName);
            }
            kinesis.waiter().waitUntilStreamExists(DescribeStreamRequest.builder().streamName(streamName).build());
        }
        sqs.createQueue(CreateQueueRequest.builder().queueName(criticalQueue).build());
        sqs.createQueue(CreateQueueRequest.builder().queueName(archiveQueue).build());
        log.info("Input mode {}; SQS output queues ready: {}, {}", inputMode, criticalQueue, archiveQueue);
    }

    private void seed() {
        // vital, min, max, severity
        Object[][] defaults = {
                {"HEART_RATE", 50.0, 120.0, "WARNING"}, {"HEART_RATE", 40.0, 140.0, "CRITICAL"},
                {"SPO2", 94.0, null, "WARNING"}, {"SPO2", 90.0, null, "CRITICAL"},
                {"TEMPERATURE", 36.0, 38.0, "WARNING"}, {"TEMPERATURE", 35.0, 39.5, "CRITICAL"},
                {"SYSTOLIC_BP", 90.0, 140.0, "WARNING"}, {"SYSTOLIC_BP", 80.0, 180.0, "CRITICAL"},
                {"DIASTOLIC_BP", 60.0, 90.0, "WARNING"}, {"DIASTOLIC_BP", 50.0, 120.0, "CRITICAL"}
        };
        for (Object[] d : defaults) {
            ClinicalThreshold t = new ClinicalThreshold();
            t.setRuleId(UUID.randomUUID().toString());
            t.setVitalType((String) d[0]);
            t.setMinimumValue((Double) d[1]);
            t.setMaximumValue((Double) d[2]);
            t.setSeverity((String) d[3]);
            t.setEnabled(true);
            t.setVersion(1L);
            t.setUpdatedAt(Instant.now().toString());
            thresholds.save(t);
        }
        log.warn("Seeded ILLUSTRATIVE default thresholds - replace with clinician-approved values");
    }
}