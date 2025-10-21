# CI/CD System Testing Guide

This guide will walk you through testing the CI/CD system with your own project. The system now uses local RabbitMQ and PostgreSQL database for better performance and easier debugging.

## 📚 Related Documentation

- **[DATABASE_SETUP.md](DATABASE_SETUP.md)**: Database setup and configuration
- **[README.md](README.md)**: Project overview and installation



## 🎯 Demo Files Available

**Valid Configuration**: `cicd-pipeline.yaml` - Demonstrates successful pipeline execution
**Invalid Configuration**: `invalid-cicd-pipeline.yaml` - Demonstrates validation error detection

Both files should be located in your project directory for easy demonstration.


## Prerequisites

- Java 21+
- Maven 3.9+
- Docker (for PostgreSQL and job execution)
  - **Important**: Make sure Docker Desktop is running before starting
- RabbitMQ (local installation)
  - **macOS**: `brew install rabbitmq`
  - **Linux**: `sudo apt install rabbitmq-server` (Ubuntu/Debian)
  - **Important**: Start RabbitMQ before running services
- Git
- Your project with `cicd-pipeline.yaml`
- All changes must be committed to Git

## 🔧 Environment Configuration

The system now uses environment variables for configuration. You'll need to set up your environment before starting the services.

### Pre-flight Checklist
Before starting the manual testing process, ensure:
- [ ] Docker Desktop is running (`docker ps` should work)
- [ ] No other services are using the ports configured in your `.env` file
- [ ] All project changes are committed to Git
- [ ] **Project is compiled and tested** (`mvn clean install` should succeed)
- [ ] Environment variables are configured (see Terminal 1 setup)


## Manual Testing Process (6 Terminals)

Run services manually for debugging and testing:

### Terminal 1️⃣: Database and RabbitMQ

**Purpose**: Start PostgreSQL database and verify RabbitMQ

**First, compile and test the project:**

```bash
cd <YOUR_PROJECT_PATH>

# Clean compile and run all tests
mvn clean install
```

**Then, set up environment variables:**

```bash
# Copy environment template (if not already done)
cp env.example .env

# Edit .env file with your settings (if needed)
# The env.example file contains all necessary environment variables with default values

# Load environment variables
source .env

# Ensure Docker Desktop is started
docker ps

# Start PostgreSQL database
docker-compose up -d postgres

# Setup database (create database, user, and schema)
./setup-database.sh

# Start RabbitMQ (if not already running)
# On macOS:
rabbitmq-server -detached

# On Linux:
# sudo systemctl start rabbitmq-server

# Verify RabbitMQ is running
rabbitmqctl status

# Check database connection
docker exec -it postgres psql -U ${DB_USER:-cicd_user} -d ${DB_NAME:-cicd_db} -c "SELECT version();"
```

**Wait for**:
- PostgreSQL: See version info `PostgreSQL 15.14` indicates successful connection
- RabbitMQ: Run `rabbitmqctl status` and see detailed status output (no errors) indicates successful startup

---

### Terminal 2️⃣: Pipeline Service

**Purpose**: Orchestrates job execution and manages pipeline state

```bash
cd <YOUR_PROJECT_PATH>

# Load environment variables
source .env

cd cicd-pipeline-service
mvn spring-boot:run
```

**Wait for this log message**:
```
Started PipelineServiceApplication in X.XXX seconds
```

This indicates the service is ready on port **${PIPELINE_SERVICE_PORT:-8080}**.

---

### Terminal 3️⃣: Job Executor Service (Docker)

**Purpose**: Executes individual jobs inside Docker containers

```bash
cd <YOUR_PROJECT_PATH>

# Load environment variables
source .env

# Build and start Job Executor Service in Docker
docker-compose up -d job-executor-service

# Watch the logs
docker logs -f cicd-job-executor-service
```

**Wait for this log message**:
```
Started JobExecutorServiceApplication in X.XXX seconds
```

This indicates the service is ready on port **${JOB_EXECUTOR_SERVICE_PORT:-8082}**.

**What you'll see**:
- RabbitMQ connection logs
- Database connection logs
- Container creation logs
- Job execution output (Maven builds, tests, etc.)
- Success/failure status for each job
- Debug information if issues occur

---

### Terminal 4️⃣: Pipeline Validation and Execution

**Purpose**: Validate pipeline configuration and execute pipeline

⚠️ **Wait until Terminal 2 and Terminal 3 both show "Started" messages before proceeding.**

#### Step 1: Validate Pipeline Configuration (Demo)

**First, demonstrate validation functionality:**

```bash
cd <YOUR_PROJECT_PATH>

# Load environment variables
source .env

cd <YOUR_PROJECT_DIRECTORY>

# Validate the correct pipeline configuration
cd <YOUR_PROJECT_PATH>/cicd-cli
mvn exec:java -Dexec.mainClass="com.company.cicd.cli.CicdCliApplication" -Dexec.args="verify <YOUR_PROJECT_DIRECTORY>/cicd-pipeline.yaml -v"
```

**Expected Output** (should show no errors):
```
Verifying pipeline configuration file: <YOUR_PROJECT_DIRECTORY>/cicd-pipeline.yaml
Pipeline configuration is valid
```

**Then, demonstrate validation errors:**

```bash
# Validate the invalid pipeline configuration
mvn exec:java -Dexec.mainClass="com.company.cicd.cli.CicdCliApplication" -Dexec.args="verify <YOUR_PROJECT_DIRECTORY>/invalid-cicd-pipeline.yaml -v"
```

**Expected Output** (showing various validation errors):
```
<YOUR_PROJECT_DIRECTORY>/invalid-cicd-pipeline.yaml:1:1: missing required field `name` in stage
<YOUR_PROJECT_DIRECTORY>/invalid-cicd-pipeline.yaml:1:1: missing required field `stage` in job
<YOUR_PROJECT_DIRECTORY>/invalid-cicd-pipeline.yaml:2:1: missing required field `script` in job
<YOUR_PROJECT_DIRECTORY>/invalid-cicd-pipeline.yaml:3:1: missing required field `image` in job
<YOUR_PROJECT_DIRECTORY>/invalid-cicd-pipeline.yaml:42:1: job `maven-integration-test` references non-existent job `non-existent-job`
<YOUR_PROJECT_DIRECTORY>/invalid-cicd-pipeline.yaml:32:1: cycle detected in `needs` requirements. maven-deploy -> maven-deploy
```

#### Step 2: Execute Valid Pipeline

**After validation demo, run the actual pipeline:**

```bash
# Run the valid pipeline
mvn exec:java -Dexec.mainClass="com.company.cicd.cli.CicdCliApplication" -Dexec.args="run --file <YOUR_PROJECT_DIRECTORY>/cicd-pipeline.yaml -v"
```

**Expected Output**:

```
Current Git state - Branch: main, Commit: <hash>
✓ Git state validation passed - no uncommitted changes
Running pipeline: cicd-pipeline.yaml

Starting pipeline execution via Pipeline Service...
✓ Pipeline Service is healthy at http://localhost:${PIPELINE_SERVICE_PORT:-8080}
✓ Jobs ordered and ready for execution

Execution ID: <uuid>
Status: PENDING
Message: Job ordering queued
Progress: 0/6 jobs completed, 0 failed

Status: EXECUTING
Status changed: null → EXECUTING
Progress: 1/6 jobs completed, 0 failed ✅
Progress: 2/6 jobs completed, 0 failed ✅
Progress: 3/6 jobs completed, 0 failed ✅
Progress: 4/6 jobs completed, 0 failed ✅
Progress: 5/6 jobs completed, 0 failed ✅
Progress: 6/6 jobs completed, 0 failed ✅

Status: SUCCESS
Status changed: EXECUTING → SUCCESS
Pipeline execution completed successfully
Completed 6/6 jobs
```

### 🎯 Demo: Validating Invalid Pipeline Configuration

**Purpose**: Demonstrate validation errors with an invalid pipeline configuration

After successfully running the valid pipeline, you can demonstrate validation errors:

```bash
cd <YOUR_PROJECT_DIRECTORY>

# Run the invalid pipeline configuration to show validation errors
cd <YOUR_PROJECT_PATH>/cicd-cli
mvn exec:java -Dexec.mainClass="com.company.cicd.cli.CicdCliApplication" -Dexec.args="verify <YOUR_PROJECT_DIRECTORY>/invalid-cicd-pipeline.yaml -v"
```

**Expected Output** (showing various validation errors):
```
<YOUR_PROJECT_DIRECTORY>/invalid-cicd-pipeline.yaml:1:1: missing required field `name` in stage
<YOUR_PROJECT_DIRECTORY>/invalid-cicd-pipeline.yaml:1:1: missing required field `stage` in job
<YOUR_PROJECT_DIRECTORY>/invalid-cicd-pipeline.yaml:2:1: missing required field `script` in job
<YOUR_PROJECT_DIRECTORY>/invalid-cicd-pipeline.yaml:3:1: missing required field `image` in job
<YOUR_PROJECT_DIRECTORY>/invalid-cicd-pipeline.yaml:42:1: job `maven-integration-test` references non-existent job `non-existent-job`
<YOUR_PROJECT_DIRECTORY>/invalid-cicd-pipeline.yaml:32:1: cycle detected in `needs` requirements. maven-deploy -> maven-deploy
```

**Demo Flow**:
1. **First**: Show valid configuration passes validation
2. **Then**: Show invalid configuration catches multiple errors
3. **Highlight**: Different types of validation errors (missing fields, circular dependencies, invalid references)

---

### Terminal 5️⃣: Job Container Logs (Detailed Output)

**Purpose**: View detailed execution logs from individual job containers

⚠️ **This terminal is only needed when running the actual pipeline execution (Step 2), not for validation (Step 1).**

**⏰ IMPORTANT TIMING**: 
- **Only start Terminal 5 after Terminal 4 runs the `run` command (Step 2)**
- **Wait for Terminal 4 to show "Status: RUNNING"** before opening Terminal 5
- If you get "docker logs requires 1 argument" error, it means no job containers exist yet
- Wait a few seconds after Terminal 4 starts, then try Terminal 5

**✅ STATUS UPDATE OPTIMIZATION**:
- **IMPROVED**: Status updates are now much faster (0.5s polling + database updates)
- If Terminal 4 shows "Status: RUNNING" but Terminal 5 shows "BUILD SUCCESS", wait 1-2 seconds
- **Solution**: The system will automatically update within 1-2 seconds, or press Ctrl+C and re-run
- The actual build is successful - status synchronization is now much faster

**🔧 TROUBLESHOOTING - Status Not Updating**:
If Terminal 4 status doesn't update after 30+ seconds:
1. **Check services**: `./health-check.sh` (auto-restarts failed services)
2. **Manual restart**: Kill and restart Job Executor Service
3. **Database check**: Check if jobs are stuck in PENDING/RUNNING state
4. **Service logs**: Check `cicd-job-executor-service/service.log` for errors
5. **Status inconsistency fix**: Run `./fix-status-inconsistency.sh` to clean up database
6. **Status sync test**: Run `./test-status-sync.sh` to diagnose synchronization issues


**All Jobs Monitoring**:
```bash
cd <YOUR_PROJECT_PATH>

# Monitor ALL job containers in one terminal - automatically shows all jobs
for container in $(docker ps -a --filter "name=job-executor-" -q); do
  echo "=== JOB CONTAINER: $container ==="
  docker logs -f $container &
done
wait
```

**What you'll see in Terminal 6**:
- ✅ All `echo` statement outputs
- ✅ Complete Maven build logs
- ✅ Java compilation output
- ✅ Test execution details
- ✅ Package artifact information
- ✅ Detailed error messages if jobs fail

**Example output for your project**:
```
=== MAVEN COMPILE JOB ===
[INFO] Scanning for projects...
[INFO] Building <YOUR_PROJECT_NAME> 1.0-SNAPSHOT
[INFO] BUILD SUCCESS
[INFO] Total time: 15.234 s
[INFO] Finished at: 2024-01-15T10:30:45Z

=== UNIT TESTS JOB ===
[INFO] Scanning for projects...
[INFO] Building <YOUR_PROJECT_NAME> 1.0-SNAPSHOT
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time: 45.123 s

=== INTEGRATION TESTS JOB ===
[INFO] Scanning for projects...
[INFO] Building <YOUR_PROJECT_NAME> 1.0-SNAPSHOT
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time: 30.456 s
```

**macOS Note**: macOS doesn't have the `watch` command by default. Use the provided `monitor-jobs.sh` script or install it with:
```bash
brew install watch
```

---

### Terminal 6️⃣: Database Monitoring (Optional)

**Purpose**: Monitor database records and job execution status

⚠️ **This terminal is only needed when running the actual pipeline execution (Step 2), not for validation (Step 1).**

```bash
cd <YOUR_PROJECT_PATH>

# 1. View database list
docker exec postgres psql -U cicd_user -d cicd_db -c "\l"

# 2. View job execution records
docker exec postgres psql -U cicd_user -d cicd_db -c "SELECT * FROM job_executions LIMIT 10;"

# 3. View pipeline execution records
docker exec postgres psql -U cicd_user -d cicd_db -c "SELECT * FROM pipeline_executions LIMIT 10;"

# 4. View stage execution records
docker exec postgres psql -U cicd_user -d cicd_db -c "SELECT * FROM stage_executions LIMIT 10;"
```

**Additional Useful Queries**:

```bash
# View latest job status
docker exec postgres psql -U cicd_user -d cicd_db -c "SELECT job_id, job_name, status, created_at FROM job_executions ORDER BY created_at DESC LIMIT 5;"

# Count tasks by status
docker exec postgres psql -U cicd_user -d cicd_db -c "SELECT status, COUNT(*) as count FROM job_executions GROUP BY status;"

# View failed tasks
docker exec postgres psql -U cicd_user -d cicd_db -c "SELECT job_id, job_name, status, error_message FROM job_executions WHERE status = 'FAILED' ORDER BY created_at DESC;"

# View running tasks
docker exec postgres psql -U cicd_user -d cicd_db -c "SELECT job_id, job_name, status, created_at FROM job_executions WHERE status = 'RUNNING' ORDER BY created_at DESC;"
```

**What you'll see**:
- Database connection status
- Job execution records with timestamps
- Pipeline and stage execution history
- Real-time status updates as jobs complete
- Error messages for failed jobs

---

## Understanding the Workflow

```
Terminal 1              Terminal 2              Terminal 3         Terminal 4         Terminal 5         Terminal 6
(DB & RabbitMQ)         (Pipeline Service)      (Job Executor)     (CLI)              (Job Logs)         (Database)
│                       │                       │                  │                  │                  │
├─ PostgreSQL:${DB_PORT:-5433}      ├─ Port ${PIPELINE_SERVICE_PORT:-8080}            ├─ Port ${JOB_EXECUTOR_SERVICE_PORT:-8082}       │                  │                  │
├─ RabbitMQ:5672        │                       │                  │                  │                  │
│                       │                       │                  ├─ Submit pipeline  │                  │
│                       │                       │                  │                  │                  │
├─ DB Ready ✅          ├─ Receive request ✅    │                  ├─ Status: PENDING  │                  │
├─ RabbitMQ Ready ✅    ├─ Order jobs           │                  │                  │                  │
│                       ├─ Submit job 1 →───────┼→ Create container│                  │                  ├─ Monitor DB
│                       │                       ├─ Start container │                  │                  ├─ job_executions
│                       │                       ├─ Execute script ─┼──────────────────→├─ docker logs -f  ├─ pipeline_executions
│                       │                       ├─ Job 1 complete ✅├─ Progress: 1/6 ✅ ├─ BUILD SUCCESS  ├─ stage_executions
│                       │                       │                  │                  │                  │
│                       ├─ Submit job 2 →───────┼→ Create container│                  │                  ├─ Real-time status
│                       │                       ├─ Execute script ─┼──────────────────→├─ === DEPENDENCY CHECK ===├─ Status updates
│                       │                       ├─ Job 2 complete ✅├─ Progress: 2/6 ✅ ├─ BUILD SUCCESS  ├─ Error tracking
│                       │                       │                  │                  │                  │
│                       ├─ Submit job 3 →───────┼→ Create container│                  │                  ├─ Query examples
│                       │                       ├─ Execute script ─┼──────────────────→├─ === UNIT TESTS ===├─ SELECT * FROM...
│                       │                       ├─ Job 3 complete ✅├─ Progress: 3/6 ✅ ├─ Tests run: X   ├─ Status counts
│                       │                       │                  │                  │                  │
│                       ├─ Submit job 4 →───────┼→ Create container│                  │                  ├─ Historical data
│                       │                       ├─ Execute script ─┼──────────────────→├─ === INTEGRATION TESTS ===├─ Job history
│                       │                       ├─ Job 4 complete ✅├─ Progress: 4/6 ✅ ├─ BUILD SUCCESS  ├─ Performance metrics
│                       │                       │                  │                  │                  │
│                       ├─ Submit job 5 →───────┼→ Create container│                  │                  ├─ Debug info
│                       │                       ├─ Execute script ─┼──────────────────→├─ === MAVEN PACKAGE ===├─ Error messages
│                       │                       ├─ Job 5 complete ✅├─ Progress: 5/6 ✅ ├─ BUILD SUCCESS  ├─ Execution times
│                       │                       │                  │                  │                  │
│                       ├─ Submit job 6 →───────┼→ Create container│                  │                  ├─ Final status
│                       │                       ├─ Execute script ─┼──────────────────→├─ === DOCKER BUILD ===├─ SUCCESS/FAILED
│                       │                       ├─ Job 6 complete ✅├─ Progress: 6/6 ✅ ├─ BUILD SUCCESS  ├─ Complete records
│                       │                       │                  │                  │                  │
│                       │                       │                  ├─ Status: SUCCESS  │                  │
```

---

## Expected Execution Times

### Typical Pipeline (cicd-pipeline.yaml):
- **Job 1 (maven-compile)**: ~15-30 seconds
- **Job 2 (maven-dependency-check)**: ~10-20 seconds
- **Job 3 (unit-tests)**: ~30-60 seconds (depends on test count)
- **Job 4 (integration-tests)**: ~20-40 seconds
- **Job 5 (maven-package)**: ~20-40 seconds
- **Job 6 (docker-build)**: ~5-10 seconds
- **Total**: Approximately 2-4 minutes

### Pipeline Stages:
- **Build Stage**: Jobs 1-2 (~25-50 seconds)
- **Test Stage**: Jobs 3-4 (~50-100 seconds)
- **Package Stage**: Jobs 5-6 (~25-50 seconds)

---

## Monitoring in Real-Time

### Terminal 1 (Database & RabbitMQ) Shows:
- PostgreSQL connection status
- RabbitMQ connection and queue status
- Database migration logs
- Message queue health checks

### Terminal 2 (Pipeline Service) Shows:
- HTTP requests from CLI
- Job submission to Job Executor via RabbitMQ
- Status polling and updates
- Final pipeline status
- Debug logs for job orchestration
- Database operations (pipeline execution tracking)

### Terminal 3 (Job Executor Service) Shows:
- RabbitMQ message consumption
- Container creation with volume mounts
- Container lifecycle events (start/stop)
- Job execution status (SUCCESS/FAILED)
- Exit codes
- Container cleanup operations
- Database updates (job execution tracking)

### Terminal 4 (CLI) Shows:
- Git validation status
- Service health checks
- Job ordering confirmation
- Real-time progress updates (1/6, 2/6, etc.)
- Final success/failure status
- Execution time

### Terminal 6 (Job Container Logs) Shows:
- ⭐ **Detailed script output** (all echo statements)
- ⭐ **Maven build logs** (compilation, testing, packaging)
- ⭐ **Java compiler output**
- ⭐ **Test execution results**
- ⭐ **Artifact generation details**
- ⭐ **Complete error messages** if jobs fail
- This is where you see the actual work being done!

---

## Stopping Services

### Quick Stop (Recommended)
```bash
cd <YOUR_PROJECT_PATH>
./start-services-local.sh -k
```

### Manual Stop
When testing is complete:

1. **Terminal 6**: Press `Ctrl+C` to stop log monitoring (if running)
2. **Terminal 5**: Press `Ctrl+C` (if still running)
3. **Terminal 3**: Press `Ctrl+C` to stop Job Executor Service
4. **Terminal 2**: Press `Ctrl+C` to stop Pipeline Service
5. **Terminal 1**: Press `Ctrl+C` to stop database (if running)

Or clean up everything at once in a new terminal:

```bash
cd <YOUR_PROJECT_PATH>
pkill -f "cicd-pipeline-service"
pkill -f "cicd-job-executor-service"
docker-compose down

# Stop RabbitMQ (optional)
brew services stop rabbitmq  # macOS
# or
sudo systemctl stop rabbitmq-server  # Linux
```

---

## Troubleshooting

### Environment Issues

```bash
# Check environment status
./check-environment.sh

# Load environment variables
source .env

# Verify environment variables are set
echo "DB_HOST: $DB_HOST"
echo "DB_PORT: $DB_PORT"
echo "RABBITMQ_HOST: $RABBITMQ_HOST"

# Check service status
./start-services-local.sh -c

# Test RabbitMQ connection
./test-rabbitmq-local.sh
```

**Problem**: `.env` file not found or not loading
**Solution**:
```bash
# Copy environment template
cp env.example .env

# Load environment variables
source .env

# Test environment loading
echo "DB_HOST: $DB_HOST"
echo "DB_PORT: $DB_PORT"
```

### Port Already in Use

```bash
# Find and kill process on port 8080
lsof -i :8080
kill -9 <PID>

# Find and kill process on port 8082
lsof -i :8082
kill -9 <PID>

# Check RabbitMQ ports
lsof -i :5672
lsof -i :15672

# Or stop all services
./start-services-local.sh -k
```

### Database Connection Issues

```bash
# Check PostgreSQL container
docker ps | grep postgres

# Check database logs
docker logs postgres

# Restart database
docker-compose down
docker-compose up -d postgres
```

### RabbitMQ Issues

```bash
# Check RabbitMQ status
rabbitmqctl status

# Check RabbitMQ logs
sudo journalctl -u rabbitmq-server -f  # Linux
# or
brew services list | grep rabbitmq     # macOS

# Restart RabbitMQ
brew services restart rabbitmq         # macOS
# or
sudo systemctl restart rabbitmq-server # Linux
```

### Uncommitted Changes Error

```bash
cd <YOUR_PROJECT_DIRECTORY>
git status
git add .
git commit -m "Your commit message"
```

### Pipeline Fails Immediately

- Check Terminal 1 for database and RabbitMQ errors
- Check Terminal 2 for Pipeline Service errors
- Check Terminal 3 for Job Executor Service errors
- Ensure all services showed "Started" before running pipeline
- Verify YAML syntax in your pipeline file
- Check Docker is running: `docker ps`

### Job Takes Too Long / Times Out

- Check Terminal 3 for actual execution progress
- Check Terminal 5 for detailed job logs
- Maven may be downloading dependencies (first run)
- Increase timeout in pipeline YAML if needed
- Check Docker resources (CPU/Memory)

---

## Success Indicators

✅ **Pipeline Succeeded When You See**:
```
Status: SUCCESS
Pipeline execution completed successfully
Completed 6/6 jobs
```

✅ **Terminal 3 Shows**:
```
Sequential job execution completed for jobId: <uuid>, status: SUCCESS
```

✅ **Database Records Created**:
- Pipeline execution record in `pipeline_executions` table
- Stage execution records in `stage_executions` table
- Job execution records in `job_executions` table

✅ **No Error Messages** in any terminal

---

## Quick Reference

### Manual Commands
| Terminal | Service | Port | Command |
|----------|---------|------|---------|
| 1 | Database & RabbitMQ | ${DB_PORT:-5433}, 5672, 15672 | `docker-compose up -d postgres` + `./test-rabbitmq-local.sh` |
| 2 | Pipeline Service | ${PIPELINE_SERVICE_PORT:-8080} | `mvn spring-boot:run` (in cicd-pipeline-service) |
| 3 | Job Executor Service | ${JOB_EXECUTOR_SERVICE_PORT:-8082} | `mvn spring-boot:run` (in cicd-job-executor-service) |
| 4 | Build CLI | - | `./mvnw clean package -DskipTests` (first time only) |
| 5 | CLI | - | `./cicd run --file cicd-pipeline.yaml -v` (2-4 min) |
| 6 | Job Logs Monitor | - | `docker logs -f <container-id>` |

### Service URLs
- **Pipeline Service**: http://localhost:${PIPELINE_SERVICE_PORT:-8080}/api
- **Job Executor Service**: http://localhost:${JOB_EXECUTOR_SERVICE_PORT:-8082}/job-executor
- **RabbitMQ Management**: http://localhost:15672 (admin/admin)
- **PostgreSQL**: localhost:${DB_PORT:-5433}

---

## Notes

- **Sequential Execution**: Jobs run one at a time based on dependencies
- **Docker Containers**: Each job runs in an isolated container
- **Volume Mounts**: Your project directory is mounted at `/workspace` inside containers
- **Git Requirement**: Only committed code can be tested to ensure reproducibility
- **Real-time Logs**: Terminal 5 shows detailed execution logs from Docker containers
- **Database Persistence**: All execution data is stored in PostgreSQL for tracking and reporting
- **Message Queue**: RabbitMQ handles asynchronous communication between services
- **Local RabbitMQ**: Better performance and easier debugging than Docker-based setup

---

## Troubleshooting Common Issues

### Docker Issues
**Problem**: `Cannot connect to the Docker daemon`
**Solution**: 
```bash
# Make sure Docker Desktop is running
open -a Docker
# Wait 10-15 seconds for Docker to fully start
docker ps
```

### RabbitMQ Issues
**Problem**: `Bootstrap failed: 5: Input/output error`
**Solution**:
```bash
# Stop and restart RabbitMQ
brew services stop rabbitmq
brew services restart rabbitmq
# Wait a few seconds, then verify
rabbitmqctl status
```

**Problem**: `Connection refused` to RabbitMQ
**Solution**:
```bash
# Check if RabbitMQ is running
brew services list | grep rabbitmq
# If not started, start it
brew services start rabbitmq
# Verify management interface
curl http://localhost:15672
```

### Port Conflicts
**Problem**: `Port already in use`
**Solution**:
```bash
# Find and kill processes using ports
lsof -ti:8080,8082,5433,5672,15672 | xargs kill -9
# Or restart your terminal and try again
```

### Database Connection Issues
**Problem**: `Connection refused` to PostgreSQL
**Solution**:
```bash
# Check if PostgreSQL container is running
docker ps | grep postgres
# If not running, start it
docker-compose up -d postgres
# Wait for it to be ready
sleep 10
# Test connection
docker exec -it postgres psql -U cicd_user -d cicd_db -c "SELECT version();"
```

### Spring Boot Application Issues
**Problem**: `UnsatisfiedDependencyException` with RabbitMQ beans
**Solution**:
```bash
# This was fixed in the latest version, but if you see it:
cd <YOUR_PROJECT_PATH>/cicd-common
mvn clean install
cd <YOUR_PROJECT_PATH>/cicd-job-executor-service
mvn clean compile
```

### CLI Issues
**Problem**: `Maven execution failed`
**Solution**:
```bash
# Compile the project first
cd <YOUR_PROJECT_PATH>
mvn clean compile -DskipTests
# Wait for BUILD SUCCESS, then try again
```

**Problem**: `Class not found or compilation errors`
**Solution**:
```bash
# Clean and recompile everything
cd <YOUR_PROJECT_PATH>
mvn clean install -DskipTests
```

## Status Synchronization Issues

### Problem: CLI shows "RUNNING" but Job Container Logs show "BUILD SUCCESS"

This is a status synchronization issue between components. Here's how to fix it:

**Quick Fix**:
```bash
# 1. Run the status inconsistency fix script
./fix-status-inconsistency.sh

# 2. Test the status synchronization
./test-status-sync.sh

# 3. Restart services if needed
./health-check.sh
```

**Root Cause**: The PipelineStatusMonitor was disabled, causing status updates to be missed.

**Permanent Fix Applied**:
- ✅ Enabled PipelineStatusMonitor with 30-second periodic checks
- ✅ Added immediate status checking after job completion
- ✅ Improved database status update logic
- ✅ Added status inconsistency detection and cleanup

### Problem: Database shows inconsistent statuses

**Symptoms**:
- Pipeline/Stage/Job marked as "RUNNING" but has `end_time` set
- CLI shows "RUNNING" but database shows "FAILED"
- Job Container Logs show "BUILD SUCCESS" but database shows "FAILED"

**Solution**:
```bash
# Run the comprehensive status fix
./fix-status-inconsistency.sh

# Verify the fix worked
./test-status-sync.sh
```

### Problem: Services not communicating properly

**Check service health**:
```bash
# Check all services
./health-check.sh

# Check individual services
curl http://localhost:${PIPELINE_SERVICE_PORT:-8080}/api/pipelines/health  # Pipeline Service
curl http://localhost:${JOB_EXECUTOR_SERVICE_PORT:-8082}/job-executor/health  # Job Executor Service
```

**Check database connectivity**:
```bash
# Test database connection
./test-database.sh

# Check for stuck jobs
docker exec postgres psql -U cicd_user -d cicd_db -c "SELECT * FROM job_executions WHERE status = 'RUNNING' AND end_time IS NOT NULL;"
```

## Next Steps

After successful testing:
- Review job outputs in Terminal 5
- Check generated artifacts (JARs, WARs) in your project's `target/` directories
- View execution history in database: `docker exec -it postgres psql -U cicd_user -d cicd_db`
- Check RabbitMQ queues: `rabbitmqctl list_queues`
- Modify pipeline YAML to add more jobs or stages
- Test with different projects by changing the working directory
- Use `./cicd report` to view execution reports

---

**Happy Testing! 🚀**