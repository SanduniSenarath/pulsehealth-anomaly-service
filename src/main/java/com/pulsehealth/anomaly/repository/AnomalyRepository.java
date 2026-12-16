package com.pulsehealth.anomaly.repository;

import com.pulsehealth.anomaly.entity.AnomalyResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbIndex;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Expression;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.enhanced.dynamodb.model.PutItemEnhancedRequest;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryEnhancedRequest;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Repository
public class AnomalyRepository {
    private final DynamoDbTable<AnomalyResult> table;
    private final DynamoDbIndex<AnomalyResult> patientIndex;
    private final DynamoDbIndex<AnomalyResult> severityIndex;

    public AnomalyRepository(DynamoDbEnhancedClient client, @Value("${anomaly.tables.anomalies}") String tableName) {
        this.table = client.table(tableName, TableSchema.fromBean(AnomalyResult.class));
        this.patientIndex = table.index(AnomalyResult.PATIENT_INDEX);
        this.severityIndex = table.index(AnomalyResult.SEVERITY_INDEX);
    }

    /** Idempotent save: returns false if this anomaly already exists (Kinesis redelivery). */
    public boolean saveIfNew(AnomalyResult r) {
        try {
            table.putItem(PutItemEnhancedRequest.builder(AnomalyResult.class)
                    .item(r)
                    .conditionExpression(Expression.builder().expression("attribute_not_exists(anomalyId)").build())
                    .build());
            return true;
        } catch (ConditionalCheckFailedException e) {
            return false;
        }
    }

    public Optional<AnomalyResult> findById(String anomalyId) {
        return Optional.ofNullable(table.getItem(Key.builder().partitionValue(anomalyId).build()));
    }

    public void update(AnomalyResult r) {
        table.updateItem(r);
    }

    /** Newest first. Uses a table scan, which is fine for an assignment-size table. */
    public List<AnomalyResult> findAll(int limit) {
        return table.scan().items().stream()
                .sorted(Comparator.comparing(AnomalyResult::getDetectedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(limit)
                .toList();
    }

    /** Newest first. */
    public List<AnomalyResult> findByPatient(String patientId, int limit) {
        return query(patientIndex, patientId, limit);
    }

    public List<AnomalyResult> findBySeverity(String severity, int limit) {
        return query(severityIndex, severity, limit);
    }

    private List<AnomalyResult> query(DynamoDbIndex<AnomalyResult> index, String pk, int limit) {
        QueryEnhancedRequest req = QueryEnhancedRequest.builder()
                .queryConditional(QueryConditional.keyEqualTo(Key.builder().partitionValue(pk).build()))
                .scanIndexForward(false)
                .limit(limit)
                .build();
        return index.query(req).stream().flatMap(p -> p.items().stream()).limit(limit).toList();
    }
}
