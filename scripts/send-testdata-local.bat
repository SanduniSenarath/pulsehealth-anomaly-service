@echo off
REM Sends every file in testdata\ to the Kinesis stream in LocalStack (run from the project folder)
docker compose cp testdata localstack:/tmp/
docker compose exec localstack sh -c "for f in /tmp/testdata/*.json; do awslocal kinesis put-record --region ap-south-1 --stream-name pulsehealth-telemetry-stream --partition-key P100 --data fileb://$f > /dev/null && echo sent $f; done"
