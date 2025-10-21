# CI/CD System Testing Guide

This guide will walk you through testing the CI/CD system with the DistributedSkiResortSystem project. The system now uses local RabbitMQ and PostgreSQL database for better performance and easier debugging.

## 🚀 Recent Optimizations

**Status Update Improvements:**
- ✅ **Faster Polling**: CLI now polls every 0.5 seconds (was 2 seconds)
- ✅ **Database Updates**: Job Executor Service updates database status immediately
- ✅ **Better UX**: Terminal 5 status updates are now much faster and more reliable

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
- DistributedSkiResortSystem project with `cicd-pipeline.yaml`
- All changes must be committed to Git

### Pre-flight Checklist
Before starting, ensure:
- [ ] Docker Desktop is running (`docker ps` should work)
- [ ] RabbitMQ is running (`rabbitmqctl status` should work)
- [ ] No other services are using ports 8080, 8082, 5433, 5672, 15672
- [ ] All project changes are committed to Git
- [ ] **Project is compiled** (`mvn clean compile -DskipTests` should succeed)

## Manual Testing Process (5 Terminals)

Run services manually for debugging and testing:

### Terminal 1️⃣: Database and RabbitMQ

**Purpose**: Start PostgreSQL database and verify RabbitMQ

```bash
cd /Users/di/tb-cicd

# 确保 Docker Desktop 已启动
docker ps

# Start PostgreSQL database
docker-compose up -d postgres

# Setup database (create database, user, and schema)
./setup-database.sh

# Start RabbitMQ (if not already running)
# On macOS:
brew services start rabbitmq
# If you get "Bootstrap failed: 5: Input/output error", try:
# brew services stop rabbitmq
# brew services restart rabbitmq
# Alternative: brew services restart rabbitmq (often works better)

# On Linux:
# sudo systemctl start rabbitmq-server

# Verify RabbitMQ is running
rabbitmqctl status

# Check database connection
docker exec -it postgres psql -U cicd_user -d cicd_db -c "SELECT version();"
```

**Wait for**:
- PostgreSQL: 看到版本信息 `PostgreSQL 15.14` 表示连接成功
- RabbitMQ: 看到 `Service 'rabbitmq' already started` 或 `Successfully started` 表示启动成功

---

### Terminal 2️⃣: Pipeline Service

**Purpose**: Orchestrates job execution and manages pipeline state

```bash
cd /Users/di/tb-cicd/cicd-pipeline-service
mvn spring-boot:run
```

**Wait for this log message**:
```
Started PipelineServiceApplication in X.XXX seconds
```

This indicates the service is ready on port **8080**.

---

### Terminal 3️⃣: Job Executor Service (Docker)

**Purpose**: Executes individual jobs inside Docker containers

```bash
cd /Users/di/tb-cicd

# Build and start Job Executor Service in Docker
docker-compose up -d job-executor-service

# Watch the logs
docker logs -f cicd-job-executor-service
```

**Wait for this log message**:
```
Started JobExecutorServiceApplication in X.XXX seconds
```

This indicates the service is ready on port **8082**.

**What you'll see**:
- RabbitMQ connection logs
- Database connection logs
- Container creation logs
- Job execution output (Maven builds, tests, etc.)
- Success/failure status for each job
- Debug information if issues occur

---

### Terminal 4️⃣: Run Your Pipeline

**Purpose**: Submit and monitor your pipeline execution

⚠️ **Wait until Terminal 2 and Terminal 3 both show "Started" messages before proceeding.**

```bash
cd /Users/di/Downloads/DistributedSkiResortSystem

# Run the pipeline using Maven
cd /Users/di/tb-cicd/cicd-cli
mvn exec:java -Dexec.mainClass="com.company.cicd.cli.CicdCliApplication" -Dexec.args="run --file /Users/di/Downloads/DistributedSkiResortSystem/cicd-pipeline.yaml -v"
```

**Expected Output**:

```
Current Git state - Branch: main, Commit: <hash>
✓ Git state validation passed - no uncommitted changes
Running pipeline: cicd-pipeline.yaml

Starting pipeline execution via Pipeline Service...
✓ Pipeline Service is healthy at http://localhost:8080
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

---

### Terminal 5️⃣: Job Container Logs (Detailed Output)

**Purpose**: View detailed execution logs from individual job containers

⚠️ **This terminal shows the actual Maven output, echo statements, and detailed error messages.**

**⏰ IMPORTANT TIMING**: 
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

**Direct Command**:
```bash
# Watch the latest job container logs
docker logs -f $(docker ps -a --filter "name=job-executor-" -q | head -1)
```

**Manual Selection**:
```bash
# Step 1: List all job containers
docker ps -a --filter "name=job-executor-" --format "table {{.ID}}\t{{.Names}}\t{{.Status}}"

# Step 2: Copy a container ID and view its logs
docker logs -f <container-id>
```

**What you'll see in Terminal 6**:
- ✅ All `echo` statement outputs
- ✅ Complete Maven build logs
- ✅ Java compilation output
- ✅ Test execution details
- ✅ Package artifact information
- ✅ Detailed error messages if jobs fail

**Example output for DistributedSkiResortSystem**:
```
=== MAVEN COMPILE JOB ===
[INFO] Scanning for projects...
[INFO] Building DistributedSkiResortSystem 1.0-SNAPSHOT
[INFO] BUILD SUCCESS
[INFO] Total time: 15.234 s
[INFO] Finished at: 2024-01-15T10:30:45Z

=== UNIT TESTS JOB ===
[INFO] Scanning for projects...
[INFO] Building DistributedSkiResortSystem 1.0-SNAPSHOT
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time: 45.123 s

=== INTEGRATION TESTS JOB ===
[INFO] Scanning for projects...
[INFO] Building DistributedSkiResortSystem 1.0-SNAPSHOT
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time: 30.456 s
```

**macOS Note**: macOS doesn't have the `watch` command by default. Use the provided `monitor-jobs.sh` script or install it with:
```bash
brew install watch
```

---

## Understanding the Workflow

```
Terminal 1              Terminal 2              Terminal 3         Terminal 4         Terminal 5
(DB & RabbitMQ)         (Pipeline Service)      (Job Executor)     (CLI)              (Job Logs)
│                       │                       │                  │                  │
├─ PostgreSQL:5433      ├─ Port 8080            ├─ Port 8082       │                  │
├─ RabbitMQ:5672        │                       │                  │                  │
│                       │                       │                  ├─ Submit pipeline  │
│                       │                       │                  │                  │
├─ DB Ready ✅          ├─ Receive request ✅    │                  ├─ Status: PENDING  │
├─ RabbitMQ Ready ✅    ├─ Order jobs           │                  │                  │
│                       ├─ Submit job 1 →───────┼→ Create container│                  ├─ docker logs -f
│                       │                       ├─ Start container │                  ├─ === MAVEN COMPILE ===
│                       │                       ├─ Execute script ─┼──────────────────→├─ mvn clean compile
│                       │                       ├─ Job 1 complete ✅├─ Progress: 1/6 ✅ ├─ BUILD SUCCESS
│                       │                       │                  │                  │
│                       ├─ Submit job 2 →───────┼→ Create container│                  ├─ === DEPENDENCY CHECK ===
│                       │                       ├─ Execute script ─┼──────────────────→├─ mvn dependency:tree
│                       │                       ├─ Job 2 complete ✅├─ Progress: 2/6 ✅ ├─ BUILD SUCCESS
│                       │                       │                  │                  │
│                       ├─ Submit job 3 →───────┼→ Create container│                  ├─ === UNIT TESTS ===
│                       │                       ├─ Execute script ─┼──────────────────→├─ mvn test
│                       │                       ├─ Job 3 complete ✅├─ Progress: 3/6 ✅ ├─ Tests run: X
│                       │                       │                  │                  │
│                       ├─ Submit job 4 →───────┼→ Create container│                  ├─ === INTEGRATION TESTS ===
│                       │                       ├─ Execute script ─┼──────────────────→├─ mvn verify
│                       │                       ├─ Job 4 complete ✅├─ Progress: 4/6 ✅ ├─ BUILD SUCCESS
│                       │                       │                  │                  │
│                       ├─ Submit job 5 →───────┼→ Create container│                  ├─ === MAVEN PACKAGE ===
│                       │                       ├─ Execute script ─┼──────────────────→├─ mvn package
│                       │                       ├─ Job 5 complete ✅├─ Progress: 5/6 ✅ ├─ BUILD SUCCESS
│                       │                       │                  │                  │
│                       ├─ Submit job 6 →───────┼→ Create container│                  ├─ === DOCKER BUILD ===
│                       │                       ├─ Execute script ─┼──────────────────→├─ echo 'Docker build...'
│                       │                       ├─ Job 6 complete ✅├─ Progress: 6/6 ✅ ├─ BUILD SUCCESS
│                       │                       │                  │                  │
│                       │                       │                  ├─ Status: SUCCESS  │
```

---

## Expected Execution Times

### DistributedSkiResortSystem Pipeline (cicd-pipeline.yaml):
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
cd /Users/di/tb-cicd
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
cd /Users/di/tb-cicd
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

# Check service status
./start-services-local.sh -c

# Test RabbitMQ connection
./test-rabbitmq-local.sh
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
cd /Users/di/Downloads/DistributedSkiResortSystem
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
| 1 | Database & RabbitMQ | 5433, 5672, 15672 | `docker-compose up -d postgres` + `./test-rabbitmq-local.sh` |
| 2 | Pipeline Service | 8080 | `mvn spring-boot:run` (in cicd-pipeline-service) |
| 3 | Job Executor Service | 8082 | `mvn spring-boot:run` (in cicd-job-executor-service) |
| 4 | Build CLI | - | `./mvnw clean package -DskipTests` (first time only) |
| 5 | CLI | - | `./cicd run --file cicd-pipeline.yaml -v` (2-4 min) |
| 6 | Job Logs Monitor | - | `docker logs -f <container-id>` |

### Service URLs
- **Pipeline Service**: http://localhost:8080/api
- **Job Executor Service**: http://localhost:8082/job-executor
- **RabbitMQ Management**: http://localhost:15672 (admin/admin)
- **PostgreSQL**: localhost:5433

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
cd /Users/di/tb-cicd/cicd-common
mvn clean install
cd /Users/di/tb-cicd/cicd-job-executor-service
mvn clean compile
```

### CLI Issues
**Problem**: `Maven execution failed`
**Solution**:
```bash
# Compile the project first
cd /Users/di/tb-cicd
mvn clean compile -DskipTests
# Wait for BUILD SUCCESS, then try again
```

**Problem**: `Class not found or compilation errors`
**Solution**:
```bash
# Clean and recompile everything
cd /Users/di/tb-cicd
mvn clean install -DskipTests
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

