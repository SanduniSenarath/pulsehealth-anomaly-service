
@echo off
setlocal

REM SQS Queue URL
set "QURL=https://sqs.ap-southeast-2.amazonaws.com/988067789831/pulsehealth-telemetry-input-queue"

REM Send all JSON files to SQS
for %%f in (testdata\*.json) do (
    aws sqs send-message --region ap-southeast-2 --queue-url "%QURL%" --message-body file://%%f

    if errorlevel 1 (
        echo Failed: %%f
    ) else (
        echo Sent: %%f
    )
)

endlocal
pause
