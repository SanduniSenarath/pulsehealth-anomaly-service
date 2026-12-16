package com.pulsehealth.anomaly.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.kinesis.KinesisClient;
import software.amazon.awssdk.services.sqs.SqsClient;

import java.net.URI;

/**
 * Credentials come from the default provider chain (ECS task role in AWS).
 * Set AWS_ENDPOINT to point everything at LocalStack for local testing.
 */
@Configuration
public class AwsConfig {

    @Value("${anomaly.aws.region}")
    private String region;

    @Value("${anomaly.aws.endpoint:}")
    private String endpoint;

    @Bean
    public DynamoDbClient dynamoDbClient() {
        var b = DynamoDbClient.builder().region(Region.of(region));
        if (!endpoint.isBlank()) b.endpointOverride(URI.create(endpoint));
        return b.build();
    }

    @Bean
    public DynamoDbEnhancedClient dynamoDbEnhancedClient(DynamoDbClient client) {
        return DynamoDbEnhancedClient.builder().dynamoDbClient(client).build();
    }

    @Bean
    public KinesisClient kinesisClient() {
        var b = KinesisClient.builder().region(Region.of(region));
        if (!endpoint.isBlank()) b.endpointOverride(URI.create(endpoint));
        return b.build();
    }

    @Bean
    public SqsClient sqsClient() {
        var b = SqsClient.builder().region(Region.of(region));
        if (!endpoint.isBlank()) b.endpointOverride(URI.create(endpoint));
        return b.build();
    }
}
