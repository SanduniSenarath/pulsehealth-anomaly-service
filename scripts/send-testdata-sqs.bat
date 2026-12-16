@echo off
REM Sends every file in testdata\ to the SQS input queue (real AWS, run from the project folder)
for /f "delims=" %%u in ('aws sqs get-queue-url --region ap-southeast-2 --queue-name pulsehealth-telemetry-input-queue --query QueueUrl --output text') do set QURL=%%u
for %%f in (testdata\*.json) do (
  aws sqs send-message --region ap-southeast-2 --queue-url %QURL% --message-body file://%%f > nul && echo sent %%f
)