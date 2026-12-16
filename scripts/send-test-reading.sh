#!/bin/bash
# Usage: ./scripts/send-test-reading.sh <spo2> [readingId]   (needs AWS CLI, LocalStack running)
SPO2=${1:-88}
RID=${2:-READ-$(date +%s)}
PAYLOAD=$(printf '{"eventId":"EVT-%s","readingId":"%s","patientId":"P001","deviceId":"DEV001","timestamp":"2026-12-11T10:30:00Z","heartRate":75,"temperature":37.0,"spo2":%s,"systolicBP":120,"diastolicBP":80}' "$RID" "$RID" "$SPO2")
aws --endpoint-url=http://localhost:4566 --region ap-south-1 kinesis put-record \
  --stream-name pulsehealth-telemetry-stream --partition-key P001 \
  --data "$(echo -n "$PAYLOAD" | base64)" 
