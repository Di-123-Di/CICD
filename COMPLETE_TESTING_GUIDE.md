# CI/CD System Complete Testing Guide

## Overview

This document provides a complete CI/CD system testing workflow, focusing on end-to-end testing with a real project using placeholder paths for customization.

### Testing Options

This guide offers two testing approaches:

1. **Automated E2E Testing (Phase 5)**: Run comprehensive automated tests using the provided test suite
2. **Manual End-to-End Testing (Phase 6)**: Test with your own real project for complete validation

The automated E2E tests include:
- Complete system flow testing (CLI → Pipeline Service → RabbitMQ → Job Executor → PostgreSQL)
- Service integration tests
- Database persistence verification
- RabbitMQ message flow testing
- Error handling and recovery testing
- Multiple pipeline execution testing

## Terminal Usage Recommendations

During testing, it's recommended to use multiple terminal windows to monitor different components in parallel:

- **Terminal 1**: Main operation terminal for executing test commands
- **Terminal 2**: Monitor service logs and status
- **Terminal 3**: Monitor database record changes
- **Terminal 4**: Monitor RabbitMQ queue status
- **Browser**: Access RabbitMQ management interface (http://localhost:15672)

## Start Testing

Please follow the detailed steps below for complete end-to-end testing.

## Phase 1: Environment Preparation and Compilation

### 1.1 Check Port Usage
**Terminal 1**: Execute the following command
```bash
./check-ports.sh
```

**Expected Result**: All ports should be free, or show currently occupied processes.

### 1.2 Start Docker Containers (Only if needed)
**Terminal 1**: If port check shows containers are not running, execute the following commands
```bash
# Start PostgreSQL container
# Start (create if doesn't exist)
docker start postgres-cicd 2>/dev/null || docker run -d --name postgres-cicd -e POSTGRES_PASSWORD=postgres -p 5433:5432 public.ecr.aws/docker/library/postgres:15

# Start RabbitMQ container
# Start (create if doesn't exist)
docker start cicd-rabbitmq 2>/dev/null || docker compose up -d rabbitmq
# If encountering 503 image pull error, use alternative:
# docker run -d --name cicd-rabbitmq -p 5672:5672 -p 15672:15672 -e RABBITMQ_DEFAULT_USER=admin -e RABBITMQ_DEFAULT_PASS=admin public.ecr.aws/docker/library/rabbitmq:3.12-management

# Verify container running status
docker ps | grep -E "(postgres-cicd|cicd-rabbitmq)"
```

**Expected Result**: Both containers should show `Up` status.

**If containers are already running, skip this step.**

### 1.3 Compile Project
**Terminal 1**: Execute the following command
```bash
mvn clean package -DskipTests
```

**Expected Result**: All modules compile successfully, generating JAR files.

---

## Phase 2: Database Setup and Verification

### 2.1 Setup Database (Create database and user only, tables created by Flyway)
**Terminal 1**: Execute the following command
```bash
PGPASSWORD=postgres ./setup-database.sh
```

**Expected Result**: Successfully create database and user (no manual business table creation).

### 2.2 Verify Database Connection
**Terminal 1**: Execute the following command
```bash
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "SELECT 1;"
```

**Expected Result**: Returns `?column?` and `1`.

### 2.3 Check Database Tables
**Terminal 1**: Execute the following command
```bash
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "\dt"
```

**Expected Result**: At this point, only see `flyway_schema_history` table (Flyway history table).
Business tables (`pipeline_executions`, `stage_executions`, `job_executions`) will be automatically created by Flyway after starting the service in Phase 4.2.

---

## Phase 3: RabbitMQ Setup and Verification

### 3.1 Verify RabbitMQ Connection
**Terminal 1**: Execute the following command
```bash
./test-rabbitmq-connection.sh
```

**Expected Result**: All tests should pass, showing "✓" marks.

### 3.2 Check RabbitMQ Management Interface
**Browser**: Open browser and visit
Visit: http://localhost:15672
- Username: admin
- Password: admin

**Expected Result**: Successfully login and see RabbitMQ management interface.

### 3.3 Check Queue Status
**Terminal 1**: Execute the following command
```bash
docker exec cicd-rabbitmq rabbitmqctl list_queues name messages consumers
```

**Expected Result**: 
At this point, since CI/CD services haven't started yet, RabbitMQ should have **no** business queues.

You might see output like this:
```
Timeout: 60.0 seconds ...
Listing queues for vhost / ...
```

This indicates the `rabbitmqctl` command is executing, but since there are no business queues, the output will be empty or timeout.

---

## Phase 4: Start CI/CD Services

### 4.1 Check Service Status
**Terminal 1**: Execute the following command
```bash
ps aux | grep java | grep -E "(cicd-pipeline|cicd-job-executor)"
```

**If services are already running, skip startup steps and proceed directly to verification.**

### 4.2 Start Pipeline Service (Only if needed)
**Terminal 1**: Execute the following command
```bash
java -jar cicd-pipeline-service/target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar &
```

**Expected Result**: Service starts successfully, showing "Started PipelineServiceApplication".

**Note**: Using `&` runs the service in background, terminal returns immediately and you can continue entering commands. If the service runs in foreground (showing startup logs without returning command prompt), press `Ctrl+C` to terminate the service, then restart.

**If Flyway Migration Error Occurs**

Ensure no manual table creation. If old version scripts were run historically, reset using the following steps to let Flyway take full control:

```bash
# Clear history (admin postgres)
PGPASSWORD=postgres psql -h localhost -p 5433 -U postgres -d cicd_db \
  -c "DROP TABLE IF EXISTS job_executions, stage_executions, pipeline_executions CASCADE;"
PGPASSWORD=postgres psql -h localhost -p 5433 -U postgres -d cicd_db \
  -c "DROP TABLE IF EXISTS flyway_schema_history CASCADE;"

# Restart Pipeline Service (Flyway will automatically create tables V1→V2→V3)
java -jar cicd-pipeline-service/target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar &
```

### 4.3 Start Job Executor Service (Only if needed)
**Terminal 2**: Execute the following command
```bash
# Open new terminal, navigate to project directory
cd <YOUR_PROJECT_PATH>/tb-cicd

# Start Job Executor Service
java -jar cicd-job-executor-service/target/cicd-job-executor-service-1.0.0-SNAPSHOT.jar &
```

**Expected Result**: Service starts successfully, showing "Started JobExecutorServiceApplication".

### 4.4 Prepare Functional Testing
**Open new Terminal 3**: Prepare for end-to-end testing

**Note**: Ensure services in Terminal 1 and Terminal 2 have started successfully, then proceed directly to next testing step.

### 4.5 Verify CI/CD Queue Creation
**Terminal 3**: Execute the following command
```bash
# Navigate to project directory
cd <YOUR_PROJECT_PATH>/tb-cicd

# Check queue status
docker exec cicd-rabbitmq rabbitmqctl list_queues name messages consumers
```

**Expected Result**: Should see the following queues:
- `cicd.job.queue` - Job queue
- `cicd.job.dlq` - Dead letter queue
- `cicd.job.status.queue` - Status update queue
- `job.retry.exhausted.dlq` - Retry exhausted dead letter queue

**Note**: Queues are automatically created when CI/CD services start, now verify services are correctly connected to queues.

---

## Phase 5: Automated E2E Testing (Optional)

### 5.1 Run Comprehensive E2E Tests
**Terminal 1**: Execute automated E2E tests
```bash
# Run comprehensive E2E tests
./tests/run-e2e-tests.sh
```

**Expected Result**: All E2E tests should pass, including:
- Java E2E integration tests
- System flow integration tests  
- BATS CLI tests (run, verify, report)
- Pipeline execution tests
- Report functionality tests
- Error handling tests

### 5.2 Clean Up Test Environment
**Terminal 1**: Clean up test data after E2E tests
```bash
# Clean up test environment
./tests/cleanup-test-data.sh
```

**Expected Result**: All test containers, networks, volumes, and data should be cleaned up.

## Phase 6: Real Project End-to-End Testing

### 6.1 Prepare Real Project
**Terminal 3**: Execute the following command
```bash
# Navigate to your real project directory
cd <YOUR_PROJECT_PATH>/<YOUR_PROJECT_NAME>

# Check project structure
ls -la
```

**Expected Result**: See project files and `cicd-pipeline.yaml` file.

### 6.2 Run CI/CD Pipeline
**Terminal 3**: Execute the following command
```bash
java -jar <YOUR_PROJECT_PATH>/tb-cicd/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run --file cicd-pipeline.yaml
```

**Expected Result**: 
- Display "Starting pipeline execution via Pipeline Service..."
- Display "✓ Jobs ordered and ready for execution"
- Display "Execution ID: X"
- Display "Status: RUNNING"

### 6.3 Monitor Database Record Changes
**Open new Terminal 4**: Execute the following command for monitoring

**Note**: If system prompts `zsh: command not found: watch`, install watch command first:
```bash
# Install watch command (macOS users)
brew install watch
```

```bash
# Navigate to project directory
cd <YOUR_PROJECT_PATH>/tb-cicd

# Monitor pipeline_executions table
watch -n 2 "PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c \"SELECT id, pipeline_name, status, start_time FROM pipeline_executions ORDER BY id DESC LIMIT 3;\""
```

**Expected Result**: See new pipeline records created, status changing from PENDING to RUNNING.

### 6.4 Monitor RabbitMQ Queue Status
**Open new Terminal 5**: Execute the following command for monitoring

**Note**: If system prompts `zsh: command not found: watch`, install watch command first (refer to 6.3 installation instructions).

```bash
# Navigate to project directory
cd <YOUR_PROJECT_PATH>/tb-cicd

# Monitor queue messages
watch -n 2 "docker exec cicd-rabbitmq rabbitmqctl list_queues name messages consumers"
```

**Expected Result**: 
- Consumer count remains 1 (Job Executor Service connected)
- Message count usually 0 (messages consumed quickly)
- If message count > 0, indicates jobs are being processed

### 6.5 Monitor Service Logs
**Open new Terminal 6**: Execute the following command for monitoring

```bash
# Navigate to project directory
cd <YOUR_PROJECT_PATH>/tb-cicd

# Monitor Pipeline Service logs (if service runs in foreground, logs display directly)
# If service runs in background, check processes using:
ps aux | grep java | grep -E "(cicd-pipeline|cicd-job-executor)"
```

**Expected Result**: See service processing message log output.

**Note**: Since services run in background, logs may not display directly. Monitor system status through RabbitMQ management interface and database monitoring.

### 6.6 Check RabbitMQ Management Interface
**Browser**: Open new tab and visit

Visit: http://localhost:15672
- Go to "Queues" page
- View `cicd.job.queue` message count changes

**Expected Result**: See messages passing through queues, message count changing in real-time.

---

## Phase 7: Verify Test Results

### 7.1 Check Pipeline Status
**Terminal 1**: Execute the following command
```bash
curl http://localhost:8080/api/actuator/health
```

**Expected Result**: Returns JSON format service health status information.

### 7.2 Check Database Final Status
**Terminal 1**: Execute the following command
```bash
# Check pipeline execution records
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "SELECT id, pipeline_name, status, start_time, end_time FROM pipeline_executions ORDER BY id DESC LIMIT 3;"

# Check job execution records
PGPASSWORD=cicd_password psql -h localhost -p 5433 -U cicd_user -d cicd_db -c "SELECT job_name, stage_name, status, start_time, end_time FROM job_executions ORDER BY id DESC LIMIT 5;"
```

**Expected Result**: See complete execution records, including start and end times.

### 7.3 Check RabbitMQ Final Status
**Terminal 1**: Execute the following command
```bash
docker exec cicd-rabbitmq rabbitmqctl list_queues name messages consumers
```

**Expected Result**: Queues should have no unprocessed messages, consumer count is 1.

---

## Phase 8: Fault Recovery Testing

### 8.1 Database Interruption Test
**Terminal 1**: Execute the following command for testing

```bash
# Stop PostgreSQL container
docker stop postgres-cicd

# Try running new pipeline
java -jar <YOUR_PROJECT_PATH>/tb-cicd/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run --file cicd-pipeline.yaml

# Restart PostgreSQL
docker start postgres-cicd
```

**Expected Result**: Pipeline should fail when database is interrupted, return to normal after restart.

### 8.2 RabbitMQ Interruption Test
**Terminal 1**: Execute the following command for testing

```bash
# Stop RabbitMQ container
docker stop cicd-rabbitmq

# Try running new pipeline
java -jar <YOUR_PROJECT_PATH>/tb-cicd/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar run --file cicd-pipeline.yaml

# Restart RabbitMQ
docker start cicd-rabbitmq
```

**Expected Result**: Pipeline should fail when RabbitMQ is interrupted, return to normal after restart.

---

## Phase 9: Cleanup and Summary

### 9.1 Stop Services
**Terminal 1**: Execute the following command
```bash
# Stop Java services
pkill -f "cicd-pipeline-service"
pkill -f "cicd-job-executor-service"

# Stop Docker containers
docker stop postgres-cicd cicd-rabbitmq
```

### 9.2 Clean Ports
**Terminal 1**: Execute the following command
```bash
./check-ports.sh
```

**Expected Result**: All ports should be free.

### 9.3 Test Summary
Check if the following items are working properly:

- ✅ PostgreSQL database connection and table creation
- ✅ RabbitMQ queue creation and message passing
- ✅ Pipeline Service and Job Executor Service startup
- ✅ Real project CI/CD pipeline execution
- ✅ Database records correctly written
- ✅ Service logs normal output
- ✅ Fault recovery mechanisms working properly

---

## Common Issue Troubleshooting

### Issue 1: Port Occupied
**Terminal 1**: Execute the following command
```bash
# Check port usage
lsof -i :8080
lsof -i :8082
lsof -i :5433
lsof -i :5672

# Kill occupying processes
kill -9 <PID>
```

### Issue 2: Database Connection Failed
**Terminal 1**: Execute the following command
```bash
# Check PostgreSQL container status
docker ps | grep postgres

# Check database logs
docker logs postgres-cicd
```

### Issue 3: RabbitMQ Connection Failed
**Terminal 1**: Execute the following command
```bash
# Check RabbitMQ container status
docker ps | grep rabbitmq

# Check RabbitMQ logs
docker logs cicd-rabbitmq
```

### Issue 4: Service Startup Failed
**Terminal 1**: Execute the following command
```bash
# Check Java version
java -version

# Check Maven compilation
mvn clean package -DskipTests

# Check service logs
java -jar cicd-pipeline-service/target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar
```

## Summary

This testing guide focuses on end-to-end testing with real projects, verifying complete CI/CD system functionality by monitoring database records, RabbitMQ queue status, and service logs. The testing process is straightforward, emphasizing core system functionality and data flow.

## Customization Instructions

Before using this guide, please replace the following placeholders with your actual values:

- `<YOUR_PROJECT_PATH>`: Replace with your actual project path (e.g., `/Users/yourname/projects`)
- `<YOUR_PROJECT_NAME>`: Replace with your actual project name (e.g., `my-awesome-project`)

Example:
- Instead of: `cd <YOUR_PROJECT_PATH>/tb-cicd`
- Use: `cd /Users/john/projects/tb-cicd`

- Instead of: `cd <YOUR_PROJECT_PATH>/<YOUR_PROJECT_NAME>`
- Use: `cd /Users/john/projects/my-awesome-project`