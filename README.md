# PulseHealth - Member 03: Anomaly Detection Service

Kinesis (from Member 02) -> rule evaluation -> DynamoDB (AnomalyResults) -> SQS critical queue (Member 04) + SQS archive queue (Member 05)

## Run locally (LocalStack)
1. `docker compose up --build`
2. Send a reading: `./scripts/send-test-reading.sh 88`   (SpO2 88 -> CRITICAL)
3. `curl localhost:8083/api/v1/anomalies/critical`
4. `curl localhost:8083/api/v1/anomalies/rules`
5. Check the log line `latencyMs=` - evidence for the "< 1 second" requirement.

## Endpoints (`/api/v1/anomalies`)
GET /patients/{id} | GET /patients/{id}/latest | GET /critical | GET /{anomalyId}
PUT /{anomalyId}/acknowledge | PUT /{anomalyId}/resolve
POST /rules | GET /rules | PUT /rules/{ruleId}

## Contracts with other members
- IN  (Kinesis, JSON): eventId, readingId, patientId, deviceId, timestamp, heartRate, temperature, spo2, systolicBP, diastolicBP
- OUT (SQS pulsehealth-critical-anomaly-queue): anomalyId, patientId, readingId, deviceId, severity, anomalyType, measuredValue, detectedAt, ruleVersion
- OUT (SQS pulsehealth-archive-queue): same payload, all WARNING + CRITICAL results

## AWS setup needed
- DynamoDB tables: AnomalyResults (PK anomalyId; GSIs patientId-detectedAt-index and severity-detectedAt-index), ClinicalThresholds (PK ruleId)
- ECS task role: dynamodb:GetItem/PutItem/UpdateItem/Query/Scan, kinesis:GetRecords/GetShardIterator/ListShards/DescribeStream, sqs:SendMessage/GetQueueUrl
- Seeded thresholds are ILLUSTRATIVE ONLY - real values must be approved by medical professionals.
