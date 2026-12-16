package com.pulsehealth.anomaly.repository;

import com.pulsehealth.anomaly.entity.ClinicalThreshold;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

import java.util.List;
import java.util.Optional;

@Repository
public class ThresholdRepository {
    private final DynamoDbTable<ClinicalThreshold> table;

    public ThresholdRepository(DynamoDbEnhancedClient client, @Value("${anomaly.tables.thresholds}") String tableName) {
        this.table = client.table(tableName, TableSchema.fromBean(ClinicalThreshold.class));
    }

    public List<ClinicalThreshold> findAll() {
        return table.scan().items().stream().toList();
    }

    public Optional<ClinicalThreshold> findById(String ruleId) {
        return Optional.ofNullable(table.getItem(Key.builder().partitionValue(ruleId).build()));
    }

    public void save(ClinicalThreshold t) {
        table.putItem(t);
    }
}
