# CI/CD System Testing Guide

This guide will walk you through testing the CI/CD system with your own pipeline using 3 separate terminal windows.

## Prerequisites

- All services must be stopped before starting
- Your project must have a valid pipeline YAML file
- All changes must be committed to Git

## Initial Setup (One-time)

Stop any running services:

```bash
cd /Users/di/tb-cicd
pkill -f "cicd-pipeline-service"
docker-compose down
```

---

## Testing Process - 4 Terminals (Recommended)

### Terminal 1️⃣: Pipeline Service

**Purpose**: Orchestrates job execution and manages pipeline state

```bash
cd /Users/di/tb-cicd/cicd-pipeline-service
java -jar target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar
```

**Wait for this log message**:
```
Started PipelineServiceApplication in X.XXX seconds
```

This indicates the service is ready on port **8080**.

---

### Terminal 2️⃣: Job Executor Service (Docker)

**Purpose**: Executes individual jobs inside Docker containers

```bash
cd /Users/di/tb-cicd
docker-compose up job-executor-service
```

**Wait for this log message**:
```
Started JobExecutorServiceApplication in X.XXX seconds
```

This indicates the service is ready on port **8082**.

**What you'll see**:
- Container creation logs
- Job execution output (Maven builds, tests, etc.)
- Success/failure status for each job
- Debug information if issues occur

---

### Terminal 3️⃣: Run Your Pipeline

**Purpose**: Submit and monitor your pipeline execution

⚠️ **Wait until Terminal 1 and Terminal 2 both show "Started" messages before proceeding.**


```bash
cd /Users/di/Downloads/DistributedSkiResortSystem
/Users/di/tb-cicd/cicd run --file .pipelines/ski-resort-pipeline-minimal.yaml -v
```

**Expected Output**:

```
Current Git state - Branch: main, Commit: <hash>
✓ Git state validation passed - no uncommitted changes
Running pipeline: .pipelines/ski-resort-pipeline.yaml

Starting pipeline execution via Pipeline Service...
✓ Pipeline Service is healthy at http://localhost:8080
✓ Jobs ordered and ready for execution

Execution ID: <uuid>
Status: PENDING
Message: Job ordering queued
Progress: 0/4 jobs completed, 0 failed

Status: EXECUTING
Status changed: null → EXECUTING
Progress: 1/4 jobs completed, 0 failed ✅
Progress: 2/4 jobs completed, 0 failed ✅
Progress: 3/4 jobs completed, 0 failed ✅
Progress: 4/4 jobs completed, 0 failed ✅

Status: SUCCESS
Status changed: EXECUTING → SUCCESS
Pipeline execution completed successfully
Completed 4/4 jobs
```

---

### Terminal 4️⃣: Job Container Logs (Detailed Output)

**Purpose**: View detailed execution logs from individual job containers

⚠️ **This terminal shows the actual Maven output, echo statements, and detailed error messages.**

**Option A - Interactive Script (Easiest)**:
```bash
cd /Users/di/tb-cicd
./monitor-jobs.sh
```

Choose option 2 to watch the latest job in real-time, or option 3 to monitor container status.

**Option B - Direct Command**:
```bash
# Watch the latest job container logs
docker logs -f $(docker ps -a --filter "name=job-executor-" -q | head -1)
```

**Option C - Manual Selection**:
```bash
# Step 1: List all job containers
docker ps -a --filter "name=job-executor-" --format "table {{.ID}}\t{{.Names}}\t{{.Status}}"

# Step 2: Copy a container ID and view its logs
docker logs -f <container-id>
```

**What you'll see in Terminal 4**:
- ✅ All `echo` statement outputs
- ✅ Complete Maven build logs
- ✅ Java compilation output
- ✅ Test execution details
- ✅ Package artifact information
- ✅ Detailed error messages if jobs fail

**Example output**:
```
=== CODE QUALITY VALIDATION STAGE ===
Checking Java version...
openjdk version "1.8.0_402"
Apache Maven 3.8.6
Current working directory:
/workspace
Listing project structure...
total 48
drwxr-xr-x 13 root root  416 Oct 13 23:39 .
drwxr-xr-x  1 root root 4096 Oct 13 23:38 ..
-rw-r--r--  1 root root  123 Oct 13 20:15 .gitignore
drwxr-xr-x  8 root root  256 Oct 13 20:15 .git
...
[INFO] Scanning for projects...
[INFO] Building ski-resort 1.0-SNAPSHOT
[INFO] BUILD SUCCESS
```

**macOS Note**: macOS doesn't have the `watch` command by default. Use the provided `monitor-jobs.sh` script or install it with:
```bash
brew install watch
```

---

## Understanding the Workflow

```
Terminal 1              Terminal 2              Terminal 3         Terminal 4
(Pipeline Service)      (Job Executor)          (CLI)              (Job Logs)
│                       │                       │                  │
├─ Port 8080            ├─ Port 8082            │                  │
│                       │                       │                  │
│                       │                       ├─ Submit pipeline  │
│                       │                       │                  │
├─ Receive request ✅    │                       ├─ Status: PENDING  │
├─ Order jobs           │                       │                  │
├─ Submit job 1 →───────┼→ Create container     │                  ├─ docker logs -f
│                       ├─ Start container      │                  ├─ === CODE QUALITY ===
│                       ├─ Execute script ──────┼──────────────────→├─ echo outputs
│                       │                       │                  ├─ mvn validate
│                       ├─ Job 1 complete ✅     ├─ Progress: 1/4 ✅ ├─ BUILD SUCCESS
│                       │                       │                  │
├─ Submit job 2 →───────┼→ Create container     │                  ├─ === COMPILATION ===
│                       ├─ Execute script ──────┼──────────────────→├─ mvn clean compile
│                       ├─ Job 2 complete ✅     ├─ Progress: 2/4 ✅ ├─ BUILD SUCCESS
│                       │                       │                  │
├─ Submit job 3 →───────┼→ Create container     │                  ├─ === TESTING ===
│                       ├─ Execute script ──────┼──────────────────→├─ mvn test
│                       ├─ Job 3 complete ✅     ├─ Progress: 3/4 ✅ ├─ Tests run: X
│                       │                       │                  │
├─ Submit job 4 →───────┼→ Create container     │                  ├─ === PACKAGING ===
│                       ├─ Execute script ──────┼──────────────────→├─ mvn package
│                       ├─ Job 4 complete ✅     ├─ Progress: 4/4 ✅ ├─ BUILD SUCCESS
│                       │                       │                  │
│                       │                       ├─ Status: SUCCESS  │
```

---

## Expected Execution Times

### Full Pipeline (ski-resort-pipeline.yaml):
- **Job 1 (code-quality)**: ~20-30 seconds
- **Job 2 (compile-all)**: ~80-100 seconds
- **Job 3 (test-all)**: ~60-120 seconds (depends on test count)
- **Job 4 (package-all)**: ~60-90 seconds
- **Total**: Approximately 4-6 minutes

### Demo Pipeline (ski-resort-pipeline-demo.yaml):
- **Job 1 (quick-validate)**: ~10-15 seconds
- **Job 2 (quick-compile)**: ~30-45 seconds
- **Job 3 (quick-test)**: ~45-90 seconds
- **Total**: Approximately 2-3 minutes

### Minimal Pipeline (ski-resort-pipeline-minimal.yaml):
- **Job 1 (build-and-test)**: ~60-90 seconds
- **Job 2 (quick-check)**: ~10-20 seconds
- **Total**: Approximately 1-2 minutes

---

## Monitoring in Real-Time

### Terminal 1 (Pipeline Service) Shows:
- HTTP requests from CLI
- Job submission to Job Executor
- Status polling and updates
- Final pipeline status
- Debug logs for job orchestration

### Terminal 2 (Job Executor Service) Shows:
- Container creation with volume mounts
- Container lifecycle events (start/stop)
- Job execution status (SUCCESS/FAILED)
- Exit codes
- Container cleanup operations

### Terminal 3 (CLI) Shows:
- Git validation status
- Service health checks
- Job ordering confirmation
- Real-time progress updates (1/4, 2/4, etc.)
- Final success/failure status
- Execution time

### Terminal 4 (Job Container Logs) Shows:
- ⭐ **Detailed script output** (all echo statements)
- ⭐ **Maven build logs** (compilation, testing, packaging)
- ⭐ **Java compiler output**
- ⭐ **Test execution results**
- ⭐ **Artifact generation details**
- ⭐ **Complete error messages** if jobs fail
- This is where you see the actual work being done!

---

## Stopping Services

When testing is complete:

1. **Terminal 4**: Press `Ctrl+C` to stop log monitoring (if running)
2. **Terminal 3**: Press `Ctrl+C` (if still running)
3. **Terminal 2**: Press `Ctrl+C` to stop Docker Compose
4. **Terminal 1**: Press `Ctrl+C` to stop Pipeline Service

Or clean up everything at once in a new terminal:

```bash
cd /Users/di/tb-cicd
pkill -f "cicd-pipeline-service"
docker-compose down
```

---

## Troubleshooting

### Port Already in Use

```bash
# Find and kill process on port 8080
lsof -i :8080
kill -9 <PID>

# Find and kill process on port 8082
lsof -i :8082
kill -9 <PID>

# Or stop Docker services
docker-compose down
```

### Uncommitted Changes Error

```bash
cd /Users/di/Downloads/DistributedSkiResortSystem
git status
git add .
git commit -m "Your commit message"
```

### Pipeline Fails Immediately

- Check Terminal 1 for error messages
- Ensure both services showed "Started" before running pipeline
- Verify YAML syntax in your pipeline file
- Check Docker is running: `docker ps`

### Job Takes Too Long / Times Out

- Check Terminal 2 for actual execution progress
- Maven may be downloading dependencies (first run)
- Increase timeout in pipeline YAML if needed
- Check Docker resources (CPU/Memory)

---

## Success Indicators

✅ **Pipeline Succeeded When You See**:
```
Status: SUCCESS
Pipeline execution completed successfully
Completed 4/4 jobs
```

✅ **Terminal 2 Shows**:
```
Sequential job execution completed for jobId: <uuid>, status: SUCCESS
```

✅ **No Error Messages** in any terminal

---

## Quick Reference

| Terminal | Service | Port | Command |
|----------|---------|------|---------|
| 1 | Pipeline Service | 8080 | `java -jar cicd-pipeline-service/target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar` |
| 2 | Job Executor | 8082 | `docker-compose up job-executor-service` |
| 3 | CLI | - | **Full**: `.pipelines/ski-resort-pipeline.yaml` (4-6 min)<br/>**Demo**: `.pipelines/ski-resort-pipeline-demo.yaml` (2-3 min)<br/>**Minimal**: `.pipelines/ski-resort-pipeline-minimal.yaml` (1-2 min) |
| 4 | Job Logs Monitor | - | `./monitor-jobs.sh` or `docker logs -f <container-id>` |

---

## Notes

- **Sequential Execution**: Jobs run one at a time based on dependencies
- **Docker Containers**: Each job runs in an isolated container
- **Volume Mounts**: Your project directory is mounted at `/workspace` inside containers
- **Git Requirement**: Only committed code can be tested to ensure reproducibility
- **Real-time Logs**: Terminal 2 shows detailed execution logs from Docker containers

---

## Next Steps

After successful testing:
- Review job outputs in Terminal 2
- Check generated artifacts (JARs, WARs) in your project's `target/` directories
- Modify pipeline YAML to add more jobs or stages
- Test with different projects by changing the working directory

---

**Happy Testing! 🚀**

