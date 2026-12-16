#!/bin/bash
awslocal kinesis create-stream --region ap-south-1 --stream-name pulsehealth-telemetry-stream --shard-count 1
awslocal sqs create-queue --region ap-south-1 --queue-name pulsehealth-critical-anomaly-queue
awslocal sqs create-queue --region ap-south-1 --queue-name pulsehealth-archive-queue