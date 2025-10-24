# CI/CD System Testing Guide

This guide will walk you through testing the CI/CD system with your own pipeline using multiple terminal windows (3 required + 1 optional for database monitoring).

## 📝 Placeholder Conventions

Throughout this guide, replace the following placeholders with your actual values:

- `<CICD_INSTALL_PATH>`: The directory where tb-cicd is installed
  - Example: `/usr/local/bin`, `/opt/tb-cicd`, or `/Users/yourname/tb-cicd`
- `<YOUR_PROJECT_PATH>`: Your project's root directory
  - Example: `/Users/yourname/projects/my-app`
- `<your-pipeline-file>`: Your pipeline YAML file name (without path)
  - Example: `my-pipeline`, `build-pipeline`, `ci-pipeline`

## Prerequisites

- All services must be stopped before starting
- Your project must have a valid pipeline YAML file in `.pipelines/` directory
- All changes must be committed to Git
- Pipeline YAML file must be located in `<YOUR_PROJECT_PATH>/.pipelines/` directory

## Initial Setup (One-time)

Stop any running services:

```bash
cd <CICD_INSTALL_PATH>
pkill -f "cicd-pipeline-service"
docker-compose down
```

---

## Testing Process - 4 Terminals (Recommended)

### Terminal 1️⃣: Pipeline Service

**Purpose**: Orchestrates job execution and manages pipeline state

```bash
cd <CICD_INSTALL_PATH>/cicd-pipeline-service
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
cd <CICD_INSTALL_PATH>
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
# Navigate to your project directory (where your .pipelines/ folder is located)
cd <YOUR_PROJECT_PATH>

# Run the pipeline (replace with your actual pipeline file name)
<CICD_INSTALL_PATH>/cicd run --file .pipelines/<your-pipeline-file>.yaml -v
```

**Example**:
```bash
cd /path/to/your/project
/usr/local/bin/cicd run --file .pipelines/my-pipeline.yaml -v
```

**Expected Output**:

```
Current Git state - Branch: main, Commit: <hash>
✓ Git state validation passed - no uncommitted changes
Running pipeline: .pipelines/<your-pipeline-file>.yaml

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

### Terminal 4️⃣: Database Monitoring (Optional)

**Purpose**: Monitor database records and job execution status

⚠️ **This terminal is only needed when running the actual pipeline execution (Step 2), not for validation (Step 1).**

```bash
# 1. View database list
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "\l"

# 2. View job execution records (with local timezone)
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "SELECT * FROM job_executions ORDER BY id DESC LIMIT 10;"

# 3. View pipeline execution records
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "SELECT * FROM pipeline_executions ORDER BY id DESC LIMIT 10;"

# 4. View stage execution records
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "SELECT * FROM stage_executions ORDER BY id DESC LIMIT 10;"
```

**Additional Useful Queries**:

```bash
# View latest job status
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "SELECT job_id, job_name, status, created_at FROM job_executions ORDER BY created_at DESC LIMIT 5;"

# Count tasks by status
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "SELECT status, COUNT(*) as count FROM job_executions GROUP BY status;"

# View failed tasks
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "SELECT job_id, job_name, status, error_message FROM job_executions WHERE status = 'FAILED' ORDER BY created_at DESC;"

# View running tasks
PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db -c "SELECT job_id, job_name, status, created_at FROM job_executions WHERE status = 'RUNNING' ORDER BY created_at DESC;"
```

---

## Understanding the Workflow

```
Terminal 1              Terminal 2              Terminal 3         Terminal 4
(Pipeline Service)      (Job Executor)          (CLI)              (Database Monitor)
│                       │                       │                  │
├─ Port 8080            ├─ Port 8082            │                  │
│                       │                       │                  │
│                       │                       ├─ Submit pipeline  │
│                       │                       │                  │
├─ Receive request ✅    │                       ├─ Status: PENDING  │
├─ Order jobs           │                       │                  │
├─ Submit job 1 →───────┼→ Create container     │                  ├─ Query DB records
│                       ├─ Start container      │                  ├─ View executions
│                       ├─ Execute script ──────┼──────────────────→├─ Monitor status
│                       │                       │                  ├─ Check progress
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

Execution times vary depending on your project size and pipeline configuration:

- **Code quality checks**: ~20-30 seconds
- **Compilation**: ~60-100 seconds (depends on project size)
- **Testing**: ~60-120+ seconds (depends on test count)
- **Packaging**: ~60-90 seconds

**Total**: Approximately 4-6 minutes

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

### Terminal 4 (Database Monitor) Shows:
- ⭐ **Pipeline execution records** (pipeline status, run number, timestamps)
- ⭐ **Stage execution details** (stage progress and status)
- ⭐ **Job execution data** (job status, error messages)
- ⭐ **Real-time database updates** as jobs complete
- ⭐ **Historical execution queries** (view past runs)
- ⭐ **Status aggregation** (count of success/failed/running jobs)
- This is where you can verify data persistence and track execution history!

---

## Stopping Services

When testing is complete:

1. **Terminal 4**: Press `Ctrl+C` to stop database queries (if running)
2. **Terminal 3**: Press `Ctrl+C` (if still running)
3. **Terminal 2**: Press `Ctrl+C` to stop Docker Compose
4. **Terminal 1**: Press `Ctrl+C` to stop Pipeline Service

Or clean up everything at once in a new terminal:

```bash
cd <CICD_INSTALL_PATH>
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
# Navigate to your project directory
cd <YOUR_PROJECT_PATH>

# Check Git status
git status

# Add and commit your changes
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
| 3 | CLI | - | `<CICD_INSTALL_PATH>/cicd run --file .pipelines/<your-pipeline-file>.yaml -v` |
| 4 | Database Monitor | 5432 | `PGPASSWORD=cicd_password psql -h localhost -p 5432 -U cicd_user -d cicd_db` |

---

## Notes

- **Sequential Execution**: Jobs run one at a time based on dependencies
- **Docker Containers**: Each job runs in an isolated container
- **Volume Mounts**: Your project directory is mounted at `/workspace` inside containers
- **Git Requirement**: Only committed code can be tested to ensure reproducibility
- **Real-time Logs**: Terminal 2 shows detailed execution logs from Docker containers
- **Database Persistence**: Terminal 4 allows monitoring of all execution records in PostgreSQL

---

## Next Steps

After successful testing:
- Review job outputs in Terminal 2
- Check generated artifacts (JARs, WARs) in your project's `target/` directories
- Modify pipeline YAML to add more jobs or stages
- Test with different projects by changing the working directory

---

**Happy Testing! 🚀**

