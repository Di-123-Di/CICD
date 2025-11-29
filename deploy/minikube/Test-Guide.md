# Minikube Deployment and Testing Guide

This guide provides instructions for deploying and testing the CI/CD system in Minikube.

## How to Use This Guide

**Before using this guide**, you need to replace the following placeholders with your actual values:

| Placeholder | Description | Example |
|-------------|-------------|---------|
| `<PROJECT_ROOT>` | Your CI/CD project root directory | `/Users/yourname/my-cicd` |
| `<EXAMPLE_PROJECT_PATH>` | Your test project path | `/Users/yourname/MyProject` |
| `<YOUR_POSTGRES_PASSWORD>` | Your PostgreSQL sudo password | `your_password` |
| `<POSTGRES_LAUNCHD_PATH>` | PostgreSQL launchd plist path | `/Library/LaunchDaemons/com.edb.launchd.postgresql-16.plist` |
| `<YOUR_GIT_REPO_URL>` | Your Git repository URL | `https://github.com/username/repo` |
| `<YOUR_PIPELINE_NAME>` | Your pipeline name (must match `pipeline.name` in YAML) | `my-build-pipeline` |
| `<YOUR_FAILURE_PIPELINE>` | Your failure test pipeline name | `my-failure-pipeline` |
| `<RUN_NUMBER>` | Pipeline run number (auto-generated, starts from 1) | `1`, `2`, `3` |
| `<STAGE_NAME>` | Your stage name (defined in pipeline YAML) | `build`, `test`, `deploy` |
| `<JOB_NAME>` | Your job name (defined in pipeline YAML) | `maven-compile`, `unit-test` |

**Note:** Your pipeline YAML files should be placed in the `<EXAMPLE_PROJECT_PATH>/.pipelines/` directory.

**⚠️ Important:** When copying scripts from this guide, make sure to:
- Copy only the content **inside** the code blocks (between ```bash and ```)
- Do **NOT** copy the markdown code block markers (```bash or ```)
- Replace all placeholders (like `<PROJECT_ROOT>`, `<YOUR_PIPELINE_NAME>`, etc.) with your actual values before running commands

## Prerequisites

### Start Required Services

**Start Docker Desktop:**
```bash
open -a Docker
```

**⚠️ Important:** Minikube uses the `docker` driver and requires the Docker daemon to be running. Make sure Docker Desktop is started and fully ready (the Docker icon in the status bar shows Docker is running).

**Start PostgreSQL:**
```bash
# Start PostgreSQL (adjust path if needed)
echo '<YOUR_POSTGRES_PASSWORD>' | sudo -S launchctl bootstrap system <POSTGRES_LAUNCHD_PATH> 2>/dev/null || echo "PostgreSQL already running or started"
```

**Start RabbitMQ:**
```bash
rabbitmq-server -detached
```

**Start MINIO (for log storage):**

Run the MINIO startup script:
```bash
cd <PROJECT_ROOT>/deploy/minikube
./start_minio.sh
```

**Note:** 
- The script is located at `deploy/minikube/start_minio.sh`
- MINIO data is stored in the `~/minio-data/` directory, **no need to recreate it for each test**
- If MINIO is already running, the script will skip the startup step
- The bucket only needs to be created once, data will be saved in the local directory
- MINIO is used to store job execution logs. The code provides default values, so MINIO configuration is optional if MINIO is running on localhost:9000.

---

## Step 1: Deploy All Services to Kubernetes

### Option 1: Deploy Using Docker Hub Images (Recommended - Fast)

Use pre-built Docker Hub images (no build required):

```bash
cd <PROJECT_ROOT>
make k8s-up-dockerhub
```

This command will:
1. Check prerequisites (Minikube, PostgreSQL, RabbitMQ, Docker)
2. Start Minikube if not running
3. Pull Docker images from Docker Hub (`linmengl28/cicd-pipeline-service:latest` and `linmengl28/cicd-job-executor-service:latest`)
4. Apply all Kubernetes manifests (Job Executor + Pipeline Service)
5. Set up external services (PostgreSQL/RabbitMQ endpoints)
6. Wait for both pods to be ready

**Advantages:**
- **Much faster** - No need to build images locally (saves 3-5 minutes)
- **No Maven required** - Uses pre-built images from Docker Hub
- **Consistent** - Uses the same images that are published on release

**Expected output:**
- Job Executor pod should be in `Running` state (2/2 containers ready: job-executor + dind sidecar)
- Pipeline Service pod should be in `Running` state (1/1 container ready)
- Both services should be accessible via Kubernetes services

### Option 2: Build from Source (For Development)

If you need to test local code changes, build images locally:

```bash
cd <PROJECT_ROOT>
make k8s-up
```

This command will:
1. Check prerequisites (Minikube, PostgreSQL, RabbitMQ, Docker)
2. Build Job Executor JAR
3. Build Pipeline Service JAR
4. Build both Docker images and load into Minikube
5. Apply all Kubernetes manifests (Job Executor + Pipeline Service)
6. Set up external services (PostgreSQL/RabbitMQ endpoints)
7. Wait for both pods to be ready

**Note:** This method takes 3-5 minutes longer because it builds images locally.

---

## Step 2: Verify Deployment

**Check all pods:**
```bash
kubectl -n cicd get pods
```

**Check all services:**
```bash
kubectl -n cicd get svc
```

**Verify Pipeline Service health:**
```bash
# Note: Port forwarding is required for CLI access (see Step 3)
# This is a temporary port-forward for health check only
kubectl -n cicd port-forward svc/pipeline-service 8080:8080 &
curl http://localhost:8080/api/pipelines/health
kill %1  # Stop temporary port-forward
```

**Verify Job Executor health (optional - for manual testing):**
```bash
# Note: Job Executor port forwarding is NOT required for normal operation
# Pipeline Service communicates with Job Executor via RabbitMQ (not direct HTTP)
# This is only for manual testing/debugging
kubectl -n cicd port-forward svc/job-executor 8082:8082 &
curl http://localhost:8082/job-executor/api/jobs/health
kill %1  # Stop port-forward
```

**Check connectivity in logs:**
```bash
# Pipeline Service logs - check RabbitMQ connection (jobs are sent via RabbitMQ)
kubectl -n cicd logs deploy/pipeline-service --tail=50 | grep -i "database\|rabbitmq"

# Job Executor logs - check RabbitMQ consumer connection
kubectl -n cicd logs deploy/job-executor -c job-executor --tail=50 | grep -i "rabbitmq\|consumer"
```

---

## Step 3: Set Up Port Forwarding for CLI Access

**⚠️ IMPORTANT: Port forwarding on port 8080 is REQUIRED for CLI access.**

The CLI (`./cicd` commands) runs on your local machine and needs to communicate with the Pipeline Service running in Kubernetes. Since the Pipeline Service is only accessible within the Kubernetes cluster, you must set up port forwarding to expose it to your local machine.

### Terminal 1: Set Up Pipeline Service Port Forwarding (REQUIRED)

```bash
# First, check if port-forward is already running
lsof -i:8080 || jobs

# If not running, start port-forward (REQUIRED for CLI commands)
kubectl -n cicd port-forward svc/pipeline-service 8080:8080 &
```

**Important Notes:** 
- **Port forwarding on 8080 is REQUIRED** - Without it, CLI commands (`./cicd run`, `./cicd status`, `./cicd report`) will fail because they cannot reach the Pipeline Service.
- Port forwarding runs continuously in the background. **Keep it running** while you use CLI commands.
- If you stop port forwarding, CLI commands will stop working until you restart it.
- **Port 8082 (Job Executor) does NOT need port forwarding** - Pipeline Service communicates with Job Executor via **RabbitMQ** (not direct HTTP). Jobs are published to RabbitMQ queue, and Job Executor consumes them from the queue. The only direct HTTP call is for the `clear-failure-tracking` endpoint (a minor cleanup operation), which uses the Kubernetes service name `job-executor:8082` and works within the cluster without port forwarding.



---

## Step 4: Execute Pipeline (Using CLI)

### Terminal 1: Execute Pipeline

You can run pipelines from any directory. The system automatically detects the Git repository from the pipeline file's location.

```bash
# Run both pipelines in parallel with separated output
./cicd run --file <EXAMPLE_PROJECT_PATH>/.pipelines/<YOUR_PIPELINE_NAME>.yaml > /tmp/<YOUR_PIPELINE_NAME>.log 2>&1 & \
./cicd run --file <EXAMPLE_PROJECT_PATH>/.pipelines/<YOUR_FAILURE_PIPELINE>.yaml > /tmp/<YOUR_FAILURE_PIPELINE>.log 2>&1 & \
wait
echo "=== Success Pipeline Output ==="
cat /tmp/<YOUR_PIPELINE_NAME>.log
echo ""
echo "=== Failure Pipeline Output ==="
cat /tmp/<YOUR_FAILURE_PIPELINE>.log
```

Or run each pipeline separately:

```bash
# Run success example
./cicd run --file <EXAMPLE_PROJECT_PATH>/.pipelines/<YOUR_PIPELINE_NAME>.yaml
```

```bash
# Run failure example (demonstrates logs feature with real compilation errors)
./cicd run --file <EXAMPLE_PROJECT_PATH>/.pipelines/<YOUR_FAILURE_PIPELINE>.yaml
```

**Note:** You should use `workingDirectory: "/workspace"` in the pipeline YAML (not `/workspace/source`).


---

## Step 5: Check Pipeline Status

### Query by Repository

Query the status of all pipelines configured for a repository:

```bash
./cicd status --repo <YOUR_GIT_REPO_URL>
```

**Note:** If the repository has multiple YAML files, this will return results for all pipelines in that repository.

### Query Specific Pipeline Run

There are two ways to query a specific pipeline run:

**Method 1: Using pipeline file path**

```bash
# Use absolute path
./cicd status <EXAMPLE_PROJECT_PATH>/.pipelines/<YOUR_PIPELINE_NAME>.yaml --run <RUN_NUMBER>
```

**Note:** The system automatically detects Git information from the pipeline file's location. The Git repository is found by searching upward from the pipeline file's directory.

**Method 2: Using pipeline name**

```bash
./cicd status <YOUR_PIPELINE_NAME> --run <RUN_NUMBER>
```

**Note:** Method 2 finds the pipeline by name. The pipeline name comes from the `pipeline.name` field in the YAML file. For example `<YOUR_PIPELINE_NAME>` or `<YOUR_FAILURE_PIPELINE>`.


---

## Step 6: Monitor Job Execution

### Terminal 2: Monitor Job Executor Logs

```bash

# Monitor logs in real-time
kubectl -n cicd logs deploy/job-executor -c job-executor -f --tail=200
```


### Terminal 3: Check Running Containers

```bash
# View running job containers (only visible during job execution)
kubectl -n cicd exec deploy/job-executor -c dind -- docker ps
```

**Expected Behavior:**
- During parallel execution, you should see multiple containers running simultaneously
- Each job runs in its own Docker container
- Containers are created in parallel (limited by `concurrentConsumers` configuration, default: 6)

---

## Step 7: Verify Results

### Terminal 3: Verify Results

```bash
# 1. Extract job execution status and exit codes from logs
kubectl -n cicd logs deploy/job-executor -c job-executor | grep -i "exit code\|completed\|status"

# 2. Query execution records in database (verify complete flow)
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "SELECT job_id, job_name, stage_name, status, start_time, end_time, log_location FROM job_executions WHERE pipeline_name IN ('<YOUR_PIPELINE_NAME>', '<YOUR_FAILURE_PIPELINE>') ORDER BY created_at DESC LIMIT 10;"

# 3. View Pipeline execution records
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "SELECT id, pipeline_name, status, run_no, created_at FROM pipeline_executions WHERE pipeline_name IN ('<YOUR_PIPELINE_NAME>', '<YOUR_FAILURE_PIPELINE>') ORDER BY created_at DESC LIMIT 5;"

# 4. Check RabbitMQ queue status (verify messages have been consumed)
rabbitmqadmin list queues
```

---

## Step 8: Test Logging Feature


### Access Logs via CLI Report

```bash
# Generate report with log links
./cicd report --pipeline <YOUR_PIPELINE_NAME> --run <RUN_NUMBER>

# Example: Generate report for run 1
./cicd report --pipeline <YOUR_PIPELINE_NAME> --run 1

# The report should show logs: <MINIO_URL> for each job
# Example output:
# jobs:
#   - name: <JOB_NAME>
#     status: success
#     logs: http://localhost:9000/cicd-logs/logs/<YOUR_PIPELINE_NAME>/<RUN_NUMBER>/<STAGE_NAME>/<JOB_NAME>/stdout.log
```

### Access Logs via API

```bash
# Note: Port forwarding on 8080 must be set up first (see Step 3)
# If not already running, start it with:
# kubectl -n cicd port-forward svc/pipeline-service 8080:8080 &

# Get log links for a specific job (replace with your run number, stage/job names)
curl http://localhost:8080/api/pipelines/<YOUR_PIPELINE_NAME>/runs/<RUN_NUMBER>/stages/<STAGE_NAME>/jobs/<JOB_NAME>/logs

# Example: Get logs for a job in build stage (run 1)
curl http://localhost:8080/api/pipelines/<YOUR_PIPELINE_NAME>/runs/1/stages/build/jobs/<JOB_NAME>/logs

# Expected JSON response:
# {
#   "log_location": "logs/<YOUR_PIPELINE_NAME>/<RUN_NUMBER>/<STAGE_NAME>/<JOB_NAME>/",
#   "stdout_url": "http://localhost:9000/cicd-logs/logs/<YOUR_PIPELINE_NAME>/<RUN_NUMBER>/<STAGE_NAME>/<JOB_NAME>/stdout.log",
#   "stderr_url": "http://localhost:9000/cicd-logs/logs/<YOUR_PIPELINE_NAME>/<RUN_NUMBER>/<STAGE_NAME>/<JOB_NAME>/stderr.log"
# }
```

### Access Logs via MINIO Console

1. Open http://localhost:9001 in your browser
2. Login with `minioadmin` / `minioadmin`
3. Navigate to the `cicd-logs` bucket
4. Browse to `logs/{pipelineName}/{runNo}/{stageName}/{jobName}/`
5. Download or view `stdout.log` and `stderr.log`



## Step 9: Test Artifacts Feature

The CI/CD system supports uploading and using artifacts from previous jobs in the pipeline. Artifacts can be specified using files, directories, and pattern matching.

### Artifacts Configuration

Artifacts are specified in the pipeline YAML file using the `artifacts` field. The system supports:

1. **Single file**: Specify a file name (e.g., `README.md`)
2. **Directory**: Specify a directory name with trailing `/` (e.g., `build/`) - uploads recursively
3. **Pattern matching**:
   - `*` matches any characters (e.g., `READ*` matches all files starting with READ, `*.java` matches all .java files)
   - `build/*/doc/` matches `doc` directories one level deep from `build` (e.g., `build/java/doc/`, `build/python/doc/`)
   - `**` matches directories at any depth (e.g., `build/**/doc/` matches all `doc` subdirectories regardless of depth)
   - `build/**/distribution` matches all subdirectories named `distribution` regardless of nesting level

### Test Pipelines

Two test pipeline files are available in the DistributedSkiResortSystem project:

1. **<YOUR_PIPELINE_NAME>.yaml** - Demonstrates successful artifact upload with real Maven build
   - Tests all three artifact pattern types (single file, directory, wildcards)
   - See "Detailed Artifact Pattern Testing" section below for comprehensive testing guide
2. **<YOUR_FAILURE_PIPELINE>.yaml** - Demonstrates failed job where artifacts are NOT uploaded

These pipelines use real Maven commands to compile, test, and package the project, generating actual artifacts.

### Run Success Pipeline

```bash
# Run the success pipeline (compiles, tests, and packages Maven project)
./cicd run --file <EXAMPLE_PROJECT_PATH>/.pipelines/<YOUR_PIPELINE_NAME>.yaml

# Check pipeline status
./cicd status <YOUR_PIPELINE_NAME> --run <RUN_NUMBER>
```

### Run Failure Pipeline

```bash
# Run the failure pipeline (intentionally fails compilation)
./cicd run --file <EXAMPLE_PROJECT_PATH>/.pipelines/<YOUR_FAILURE_PIPELINE>.yaml

# Check pipeline status (should show failed status)
./cicd status <YOUR_FAILURE_PIPELINE> --run <RUN_NUMBER>
```

### Verify Artifacts Upload

**Check Job Artifacts**

Use this query to view artifacts for a specific job. It intelligently shows:
- If job is completed: shows the just-completed job's artifacts
- If job is still running: shows the previous completed run's artifacts  
- Supports querying by run number or automatically finds the latest

```bash

# Option 1: View all jobs' artifacts for a specific pipeline (latest run)
# Shows artifact status for every job in the pipeline
# Uses run number from artifact URLs to identify jobs from the same run
PGPASSWORD=cicd_password psql -h localhost -U cicd_user -d cicd_db << 'EOF'
WITH latest_run_info AS (
    -- Extract run number from the most recent job with artifacts
    SELECT 
        (regexp_match(artifact_urls::text, '/<YOUR_PIPELINE_NAME>/(\d+)/'))[1]::int as run_no,
        start_time as reference_time
    FROM job_executions
    WHERE pipeline_name = '<YOUR_PIPELINE_NAME>'  -- Change pipeline name here
    AND artifact_urls IS NOT NULL 
    AND artifact_urls != '[]'
    ORDER BY start_time DESC
    LIMIT 1
),
pipeline_jobs AS (
    -- Get all jobs from the same run (using run_no from pipeline_executions table)
    SELECT 
        je.job_name,
        je.stage_name,
        je.status,
        je.start_time,
        je.artifact_urls
    FROM job_executions je
    JOIN stage_executions se ON je.stage_execution_id = se.id
    JOIN pipeline_executions pe ON se.pipeline_execution_id = pe.id
    WHERE pe.pipeline_name = '<YOUR_PIPELINE_NAME>'  -- Change pipeline name here
    AND pe.run_no = (SELECT run_no FROM latest_run_info)  -- Explicitly filter by run number
    ORDER BY je.start_time ASC
)
SELECT 
    '=== ' || job_name || ' (Stage: ' || stage_name || ') ===' as job_section,
    CASE 
        WHEN status = 'RUNNING' OR status = 'PENDING' THEN 
            'Status: ' || status || ' (artifacts not yet collected)'
        WHEN status = 'SUCCESS' OR status = 'FAILED' THEN
            'Status: ' || status || E'\nArtifact Count: ' || 
            CASE 
                WHEN artifact_urls IS NULL OR artifact_urls = '[]' THEN '0'
                ELSE jsonb_array_length(artifact_urls::jsonb)::text
            END || E'\nArtifact URLs:\n' ||
            CASE
                WHEN artifact_urls IS NULL OR artifact_urls = '[]' THEN '  (No artifacts collected)'
                ELSE jsonb_pretty(artifact_urls::jsonb)
            END
        ELSE 'Status: ' || status
    END as job_details
FROM pipeline_jobs;
EOF

# Option 2:Query specific pipeline and job (finds latest completed run automatically)
# Change '<YOUR_PIPELINE_NAME>' and 'package' to your pipeline/job names
PGPASSWORD=cicd_password psql -h localhost -U cicd_user -d cicd_db << 'EOF'
\x on
WITH target_job AS (
    -- Find the most recent completed job for this pipeline/job combination
    SELECT 
        job_id,
        job_name,
        stage_name,
        pipeline_name,
        status,
        start_time,
        artifact_urls
    FROM job_executions
    WHERE pipeline_name = '<YOUR_PIPELINE_NAME>'  -- Change pipeline name here
    AND job_name = 'compile'                            -- Change job name here
    AND status IN ('SUCCESS', 'FAILED')                 -- Only completed jobs
    ORDER BY start_time DESC
    LIMIT 1
)
SELECT 
    job_name,
    stage_name,
    status,
    start_time::timestamp(0) as completed_at,
    CASE 
        WHEN artifact_urls IS NULL THEN 0
        WHEN artifact_urls = '[]' THEN 0
        ELSE jsonb_array_length(artifact_urls::jsonb)
    END as artifact_count,
    CASE
        WHEN artifact_urls IS NULL OR artifact_urls = '[]' THEN 'No artifacts collected'
        ELSE jsonb_pretty(artifact_urls::jsonb)
    END as artifact_urls
FROM target_job;
EOF
```


**Browse Artifacts in Minio Console** (Recommended for easy access):

1. Open http://localhost:9001 in your browser
2. Login with `minioadmin` / `minioadmin`
3. Navigate to: `cicd-logs` bucket → `artifacts/` → `<pipeline-name>/` → `<run-number>/` → `<stage>/` → `<job-name>/`
4. Click on any file to download

**Or use Minio CLI**:

```bash
# List artifacts for a specific job
# Replace <RUN_NUMBER> with your actual run number, and use your actual stage/job names
mc ls -r local/cicd-logs/artifacts/<YOUR_PIPELINE_NAME>/<RUN_NUMBER>/<STAGE_NAME>/<JOB_NAME>/

# Example: List artifacts for compile job in build stage (run 1)
mc ls -r local/cicd-logs/artifacts/<YOUR_PIPELINE_NAME>/1/build/compile/

# List all runs for a pipeline
mc ls local/cicd-logs/artifacts/<YOUR_PIPELINE_NAME>/
```

**Use CLI Report Command**:

```bash
# View job artifacts through CLI report
./cicd report --pipeline <YOUR_PIPELINE_NAME> --run <RUN_NUMBER> --stage <STAGE_NAME> --job <JOB_NAME>

# Example: View artifacts for compile job in build stage (run 1)
./cicd report --pipeline <YOUR_PIPELINE_NAME> --run 1 --stage build --job compile

# This will display:
# - Job status
# - Artifact count
# - List of artifact URLs with file paths
```

### Detailed Artifact Pattern Testing

The `<YOUR_PIPELINE_NAME>.yaml` is designed to test all three artifact pattern types comprehensively using a real Maven project.

#### Pattern Type 1: Single File (Compile Job)

**What it tests**: Specifying individual files by name

```yaml
compile:
  - stage: build
  - artifacts:
    - README.md    # Single file at workspace root
    - pom.xml      # Maven configuration file
```

**Expected results**:
- 2 artifacts uploaded
- Files can be directly accessed from Minio
- Text files (can be opened in browser/editor)

**Verification**:
```bash
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "
SELECT 
    job_name, 
    stage_name,
    CASE 
        WHEN artifact_urls IS NULL OR artifact_urls = '[]' THEN '0 artifacts'
        ELSE jsonb_array_length(artifact_urls::jsonb) || ' artifacts'
    END as count
FROM job_executions 
WHERE pipeline_name = '<YOUR_PIPELINE_NAME>' 
AND job_name = 'compile'
ORDER BY start_time DESC LIMIT 1;"
```

#### Pattern Type 2: Directory (Test Job)

**What it tests**: Uploading entire directories recursively

```yaml
test:
  - stage: test
  - artifacts:
    - server-spring/target/classes/  # Directory with trailing /
```

**Expected results**:
- All files and subdirectories within `target/classes/` are uploaded recursively
- Directory structure is preserved in Minio
- Includes all compiled `.class` files (binary format)

**Key point**: The trailing `/` is important - it indicates a directory pattern

#### Pattern Type 3: Pattern Matching (Test Job)

##### 3a. Single Star (`*`) - Same Level Matching

**What it tests**: Wildcard matching at the same directory level

```yaml
test:
  - artifacts:
    - server-spring/target/*.jar  # All JARs directly in target/
```

**Key point**: Single `*` only matches **one directory level**

**Example**:
```
Pattern: server-spring/target/*.jar
  ✅ Matches: server-spring/target/server-spring-1.0-SNAPSHOT.jar
  ❌ Doesn't match: server-spring/target/classes/foo.jar (too deep)
```

##### 3b. Double Star (`**`) - Any Depth Matching

**What it tests**: Wildcard matching at any depth

```yaml
test:
  - artifacts:
    - "server-spring/**/neu/**/*.java"  # All .java files in neu package at any depth
```

**Key point**: Double `**` matches **unlimited directory levels**

**Example comparison**:
```
Single star:  server-spring/target/*.jar
  ✅ Matches: server-spring/target/app.jar
  ❌ Doesn't match: server-spring/target/lib/app.jar (two levels deep)

Double star:  server-spring/**/neu/**/*.java  
  ✅ Matches: server-spring/src/main/java/neu/cs6650/service/SkierService.java
  ✅ Matches: server-spring/target/classes/neu/cs6650/service/SkierService.java
  ✅ Works at any depth under neu/ package
```

#### Complete Verification Commands

**Quick overview of all jobs**:
```bash
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "
SELECT 
    job_name, 
    stage_name,
    status,
    CASE 
        WHEN artifact_urls IS NULL OR artifact_urls = '[]' THEN '0'
        ELSE jsonb_array_length(artifact_urls::jsonb)::text
    END as artifact_count
FROM job_executions 
WHERE pipeline_name = '<YOUR_PIPELINE_NAME>' 
ORDER BY start_time DESC
LIMIT 4;"
```

**Expected artifact counts per job**:
| Job     | Stage   | Pattern Type | Expected Count | Notes |
|---------|---------|--------------|----------------|-------|
| compile | build   | Single File  | 2              | README.md, pom.xml (text files) |
| test    | test    | Directory + Single Star + Double Star | 8-15 | .class files (binary), .jar files, .java source files |

**View sample artifact URLs**:
```bash
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "
SELECT 
    job_name,
    jsonb_array_length(artifact_urls::jsonb) as count,
    (artifact_urls::jsonb->0)::text as first_artifact
FROM job_executions 
WHERE pipeline_name = '<YOUR_PIPELINE_NAME>' 
AND artifact_urls IS NOT NULL 
AND artifact_urls != '[]'
ORDER BY start_time DESC 
LIMIT 4;"
```

**Browse artifacts in Minio**:
```bash
# List all artifacts for the latest run
mc ls -r local/cicd-logs/artifacts/<YOUR_PIPELINE_NAME>/<run_number>/

# Check specific job artifacts (replace with your run number, stage/job names)
mc ls -r local/cicd-logs/artifacts/<YOUR_PIPELINE_NAME>/<RUN_NUMBER>/<STAGE_NAME>/<JOB_NAME>/

# Example: Check compile job artifacts in build stage (run 1)
mc ls -r local/cicd-logs/artifacts/<YOUR_PIPELINE_NAME>/1/build/compile/
```

#### Important Notes

⚠️ **About .class files**: 
- Java `.class` files are compiled bytecode (binary format), NOT executable programs
- They cannot be opened directly with text editors on macOS/Windows
- They are meant to be packaged in JAR files for deployment
- Use Java decompiler tools (like `javap`) to inspect them if needed

✅ **Useful artifacts to download**:
- From **compile** job: `README.md` and `pom.xml` (text files - can be opened in browser/editor)
- From **test** job: 
  - `.jar` files (can be executed/deployed)
  - `.class` files (compiled bytecode for verification)
  - `.java` source files (can be viewed in text editor)

#### Troubleshooting Artifact Collection

If artifacts are missing:

1. **Check artifact collector logs**:
```bash
kubectl logs -n cicd <job-executor-pod> -c job-executor | grep -A 10 "Collecting artifacts"
```

2. **Verify pattern matching**:
```bash
# Look for log messages like:
# "Found X matching paths for pattern Y"
# "Collected Z artifacts from container"
```

3. **Check Minio directly**:
```bash
mc ls -r local/cicd-logs/artifacts/ | grep <YOUR_PIPELINE_NAME>
```

### Test Artifact Download in Dependent Jobs

To verify artifacts are uploaded correctly:

```bash
# Check job executor logs for artifact upload messages
kubectl -n cicd logs deploy/job-executor -c job-executor | grep -i "artifact\|upload" | tail -20

# Look for messages like:
# "Successfully uploaded artifact: ... to artifacts/<YOUR_PIPELINE_NAME>/<RUN_NUMBER>/..."
# "Successfully updated database with X artifact URLs for jobId: ..."
```

### Verify Artifacts in Reports

**Via CLI Report:**

```bash
# Job-level report with artifacts (replace with your run number, stage/job names)
./cicd report --pipeline <YOUR_PIPELINE_NAME> --run <RUN_NUMBER> --stage <STAGE_NAME> --job <JOB_NAME>

# Stage-level report (shows artifacts for all jobs in a stage)
./cicd report --pipeline <YOUR_PIPELINE_NAME> --run <RUN_NUMBER> --stage <STAGE_NAME>

# Run-level report (shows artifacts for all jobs in all stages)
./cicd report --pipeline <YOUR_PIPELINE_NAME> --run <RUN_NUMBER>

# Example: Job-level report for compile job in build stage (run 1)
./cicd report --pipeline <YOUR_PIPELINE_NAME> --run 1 --stage build --job compile

# Example: Stage-level report for build stage (run 1)
./cicd report --pipeline <YOUR_PIPELINE_NAME> --run 1 --stage build
```

**Via REST API:**

```bash
# Get job report with artifacts (replace with your run number, stage/job names)
curl http://localhost:8080/api/pipelines/<YOUR_PIPELINE_NAME>/report/<RUN_NUMBER>/<STAGE_NAME>/<JOB_NAME>

# Example: Get report for compile job in build stage (run 1)
curl http://localhost:8080/api/pipelines/<YOUR_PIPELINE_NAME>/report/1/build/compile

# Expected JSON response includes YAML with artifacts section (example):
# {
#   "yaml": "pipeline:\n  name: <YOUR_PIPELINE_NAME>\n  ...\n  artifacts:\n    - path: README.md\n      url: http://localhost:9000/cicd-logs/artifacts/<YOUR_PIPELINE_NAME>/<RUN_NUMBER>/<STAGE_NAME>/<JOB_NAME>/README.md\n    - path: pom.xml\n      url: http://localhost:9000/cicd-logs/artifacts/<YOUR_PIPELINE_NAME>/<RUN_NUMBER>/<STAGE_NAME>/<JOB_NAME>/pom.xml"
# }
```

### Artifact Upload Behavior

**Important Notes:**
- Artifacts are uploaded **only if the job succeeds** (completes with exit code 0)
- Failed jobs do not upload artifacts (demonstrated by `<YOUR_FAILURE_PIPELINE>.yaml`)
- Artifacts are uploaded to MINIO after job completion
- Artifact URLs are stored in the database and included in reports
- The success pipeline demonstrates real Maven artifacts: compiled classes, test reports, JAR/WAR files

### Compare Success vs Failure Pipeline

**Success Pipeline Results:**
```bash
# Check artifacts for successful jobs
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "SELECT job_name, stage_name, status, artifact_urls FROM job_executions WHERE pipeline_name = '<YOUR_PIPELINE_NAME>' AND artifact_urls IS NOT NULL ORDER BY start_time;"
```

**Failure Pipeline Results:**
```bash
# Check that failed job has no artifacts
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "SELECT job_name, stage_name, status, artifact_urls FROM job_executions WHERE pipeline_name = '<YOUR_FAILURE_PIPELINE>' ORDER BY start_time;"
# Expected: compile-fail job should have status=FAILED and artifact_urls=NULL
```

### Troubleshooting Artifacts

**Check if artifacts were uploaded:**

```bash
# Check MINIO directly for success pipeline
mc ls -r local/cicd-logs/artifacts/<YOUR_PIPELINE_NAME>/<RUN_NUMBER>/

# Check specific job artifacts (replace with your run number, stage/job names)
mc ls -r local/cicd-logs/artifacts/<YOUR_PIPELINE_NAME>/<RUN_NUMBER>/<STAGE_NAME>/<JOB_NAME>/

# Example: Check compile job and test job artifacts (run 1)
mc ls -r local/cicd-logs/artifacts/<YOUR_PIPELINE_NAME>/1/build/compile/
mc ls -r local/cicd-logs/artifacts/<YOUR_PIPELINE_NAME>/1/test/test/

# Check MINIO for failure pipeline (should be empty or not exist)
mc ls -r local/cicd-logs/artifacts/<YOUR_FAILURE_PIPELINE>/<RUN_NUMBER>/ 2>&1 || echo "No artifacts directory (expected for failed pipeline)"

# Check database for all artifacts
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "SELECT job_id, job_name, pipeline_name, status, artifact_urls FROM job_executions WHERE artifact_urls IS NOT NULL ORDER BY start_time DESC LIMIT 10;"
```

**Check artifact upload process:**

```bash
# View job executor logs for artifact upload
kubectl -n cicd logs deploy/job-executor -c job-executor | grep -i "artifact\|upload" | tail -30

# Look for messages like:
# "Successfully uploaded artifact: ... to artifacts/<YOUR_PIPELINE_NAME>/<RUN_NUMBER>/..."
# "Successfully updated database with X artifact URLs for jobId: ..."
```

---

## Step 10: Check Kubernetes Running Status

### Method 1: Using Kubernetes Dashboard (Web UI)

Enable and start the Dashboard:

```bash
minikube addons enable dashboard
minikube dashboard
```

The Dashboard will automatically open in your browser, where you can view:
- Pods, Deployments, Services status
- Resource usage (CPU, memory)
- Real-time logs
- Events and configuration information

**Important:** Select the `cicd` namespace in the Dashboard to view Job Executor resources.

### Method 2: Using kubectl Commands

```bash
# View pods status (both Job Executor and Pipeline Service)
kubectl -n cicd get pods

# View all resources status
kubectl -n cicd get all

# View detailed pod information
kubectl -n cicd describe pod -l app=job-executor
kubectl -n cicd describe pod -l app=pipeline-service

# View job-executor logs
kubectl -n cicd logs deploy/job-executor -c job-executor --tail=100

# View pipeline-service logs
kubectl -n cicd logs deploy/pipeline-service --tail=100

# Monitor pods status in real-time
kubectl -n cicd get pods -w

# View events (understand pod status changes)
kubectl -n cicd get events --sort-by='.lastTimestamp'

# Check service endpoints
kubectl -n cicd get svc
kubectl -n cicd get endpoints
```


---

## Step 11: Quick Smoke Test Using Makefile

For a complete automated smoke test that sets up the environment and runs example pipelines:

### Complete Process:

**Prerequisites:**
- All services deployed to Kubernetes (via `make k8s-up`)
- **Port forwarding on 8080 set up for Pipeline Service (Step 3) - REQUIRED for CLI access**

**Run Smoke Test:**

**Prerequisites:**

Before running the smoke test, ensure the following services are running:

1. **PostgreSQL:**
   ```bash
   # Start PostgreSQL (adjust path if needed)
   echo '<YOUR_POSTGRES_PASSWORD>' | sudo -S launchctl bootstrap system <POSTGRES_LAUNCHD_PATH> 2>/dev/null || echo "PostgreSQL already running or started"
   ```

2. **RabbitMQ:**
   ```bash
   rabbitmq-server -detached
   ```

3. **Minikube:**
   ```bash
   # Check if Minikube is running
   minikube status
   
   # If not running, start Minikube
   minikube start
   ```

4. **Docker Desktop:**
   ```bash
   open -a Docker
   ```
   ⚠️ **Important:** Minikube uses the `docker` driver and requires the Docker daemon to be running. Make sure Docker Desktop is started and fully ready (the Docker icon in the status bar shows Docker is running).

5. **MINIO (for log storage):**
   ```bash
   # Check if MINIO is installed
   if ! command -v minio &> /dev/null; then
     echo "MINIO is not installed. Installing via Homebrew..."
     brew install minio
   fi
   
   # Check if MINIO client is installed
   if ! command -v mc &> /dev/null; then
     echo "MINIO client (mc) is not installed. Installing via Homebrew..."
     brew install minio/stable/mc
   fi
   
   # Create data directory (if it doesn't exist)
   mkdir -p ~/minio-data
   
   # Check if MINIO is running (compatible with macOS and zsh)
   if ps aux | grep -v grep | grep -q "minio server"; then
     echo "MINIO is already running"
   else
     # Start MINIO (run in background)
     echo "Starting MINIO server..."
     MINIO_ROOT_USER=minioadmin MINIO_ROOT_PASSWORD=minioadmin minio server ~/minio-data --console-address :9001 > /dev/null 2>&1 &
     MINIO_PID=$!
     sleep 5
     # Verify MINIO process is still running
     if ! kill -0 "$MINIO_PID" 2>/dev/null; then
       echo "Warning: MINIO process may have failed to start. Check logs with: ps aux | grep minio"
     fi
   fi
   
   # Check if MINIO is accessible (wait for service to respond)
     echo "Waiting for MINIO to be ready..."
   max_attempts=30
   attempt=0
   minio_ready=false
   while [ "$attempt" -lt "$max_attempts" ]; do
     # Try health endpoint first
     if curl -s -f http://localhost:9000/minio/health/live > /dev/null 2>&1; then
       minio_ready=true
       break
     fi
     # Try root endpoint as fallback
     if curl -s -f http://localhost:9000 > /dev/null 2>&1; then
       minio_ready=true
       break
     fi
     # Try mc command as last resort
     if mc alias set local http://localhost:9000 minioadmin minioadmin > /dev/null 2>&1; then
       if mc admin info local > /dev/null 2>&1; then
         minio_ready=true
         break
       fi
     fi
     attempt=$((attempt + 1))
     if [ $((attempt % 5)) -eq 0 ]; then
       echo "Waiting for MINIO to be ready... (attempt $attempt/$max_attempts)"
     fi
     sleep 2
   done
   if [ "$minio_ready" = "true" ]; then
     echo "MINIO is ready"
   else
     echo "Warning: MINIO may not be fully ready, but continuing..."
   fi
   
   # Automatically create bucket (if it doesn't exist)
   echo "Ensuring 'cicd-logs' bucket exists..."
   mc alias set local http://localhost:9000 minioadmin minioadmin 2>/dev/null || true
   if mc ls local/cicd-logs > /dev/null 2>&1; then
     echo "Bucket 'cicd-logs' already exists"
   else
     echo "Creating bucket 'cicd-logs'..."
     mc mb local/cicd-logs
     echo "Bucket 'cicd-logs' created successfully"
   fi
   ```

**Run Smoke Test:**

```bash
cd <PROJECT_ROOT>
make k8s-smoke
```
---

## Quick Cleanup

When you need to clean up the environment and test from scratch, use the following commands:

### Stop Port Forwarding

**⚠️ Warning:** Stopping port forwarding on 8080 will disable CLI access. Only stop it if you no longer need to run CLI commands.

If port forwarding is running, find and kill the process:
```bash
# Stop Pipeline Service port forwarding (REQUIRED for CLI access)
# ⚠️ Warning: This will disable CLI commands until you restart port forwarding
lsof -ti:8080 | xargs kill -9 2>/dev/null || echo "Pipeline Service port-forward not running"

# Stop Job Executor port forwarding (optional - only if you set it up for manual testing)
lsof -ti:8082 | xargs kill -9 2>/dev/null || echo "Job Executor port-forward not running"
```

### Clean Up Kubernetes Resources

```bash
cd <PROJECT_ROOT>
make k8s-down
```

This will:
- Delete all Kubernetes resources in the `cicd` namespace (Job Executor + Pipeline Service)
- Release ports 8080 and 8082 (ports used by services)
- Clean up deployments, services, configmaps and secrets

### Stop Minikube (Optional)

If you need to completely stop Minikube:
```bash
minikube stop
```

If you need to delete the Minikube cluster (complete cleanup):
```bash
minikube delete
```

### Stop RabbitMQ

Gracefully find and stop RabbitMQ:
```bash
rabbitmqctl stop
```

Or force kill:
```bash
lsof -ti:5672,15672 | xargs kill -9 2>/dev/null || echo "RabbitMQ not running"
```

### Stop MINIO

```bash
# Find and stop MINIO process
pkill -f "minio server" || echo "MINIO not running"

# Or force kill (if the above command doesn't work)
lsof -ti:9000,9001 | xargs kill -9 2>/dev/null || echo "MINIO not running"

# Delete data directory (⚠️ This will delete all logs!)
# rm -rf ~/minio-data
```

### Release All Ports at Once

**⚠️ Warning:** The following command will force stop processes listening on the specified ports. Please note:

```bash
# Release all ports (8080, 8082, 5432, 5672, 15672, 9000, 9001)
lsof -ti:8080 -ti:8082 -ti:5432 -ti:5672 -ti:15672 -ti:9000 -ti:9001 | xargs kill -9 2>/dev/null || echo "No processes to release"
```

**This command will stop:**
- ✅ Pipeline Service port forwarding (port 8080)
- ✅ Job Executor port forwarding (port 8082) - if running
- ⚠️ PostgreSQL (port 5432) - **may not stop** (if running as a system service, it may automatically restart)
- ✅ RabbitMQ server (port 5672)
- ✅ RabbitMQ management UI (port 15672)
- ✅ MINIO (ports 9000, 9001)

**Important Notes:**
- **PostgreSQL**: If PostgreSQL is running as a system service via `launchctl`, this command may not stop it. Even if the process listening on port 5432 is killed, the system service manager may automatically restart PostgreSQL. To completely stop PostgreSQL, use `launchctl bootout` (see the "Stop PostgreSQL" section above).

---

---

## Step 12: Test Pipeline Service in Kubernetes (Complete Flow)

This section provides a complete end-to-end test of the Pipeline Service deployed in Kubernetes.

### Prerequisites

1. Job Executor Service is deployed and running in Kubernetes (Step 1)
2. Pipeline Service is deployed to Kubernetes (Step 2)
3. External services (PostgreSQL, RabbitMQ) are configured and accessible
4. MINIO is running for log storage

### Step 12.1: Verify All Services Are Running

```bash
# Check all pods
kubectl -n cicd get pods

# Expected output should show:
# - job-executor pod (with dind sidecar)
# - pipeline-service pod
# All pods should be in "Running" state

# Check all services
kubectl -n cicd get svc

# Expected services:
# - job-executor (ClusterIP)
# - pipeline-service (ClusterIP)
# - postgresql-external (ClusterIP)
# - rabbitmq-external (ClusterIP)
```

### Step 12.2: Verify Pipeline Service Health

```bash
# Note: Port forwarding on 8080 must be set up first (see Step 3)
# If not already running, start it with:
# kubectl -n cicd port-forward svc/pipeline-service 8080:8080 &

# Test health endpoint
curl http://localhost:8080/api/pipelines/health

# Expected output: "Pipeline Service is running"

# Test actuator health endpoint
curl http://localhost:8080/api/actuator/health

# Note: Do NOT stop port-forward if you need CLI access
# Only stop it if you're done with CLI commands:
# kill %1
```

### Step 12.3: Verify Connectivity from Pipeline Service Pod

```bash
# Test PostgreSQL connection
kubectl -n cicd exec deploy/pipeline-service -- sh -c 'echo "Testing PostgreSQL..."'
kubectl -n cicd logs deploy/pipeline-service | grep -i "database\|postgres" | tail -5

# Test RabbitMQ connection
kubectl -n cicd logs deploy/pipeline-service | grep -i "rabbitmq\|amqp" | tail -5

# Test RabbitMQ connection (jobs are sent via RabbitMQ, not direct HTTP)
kubectl -n cicd logs deploy/pipeline-service | grep -i "rabbitmq\|published.*rabbitmq" | tail -5

# Verify Job Executor is consuming from RabbitMQ
kubectl -n cicd logs deploy/job-executor -c job-executor | grep -i "listening.*queue\|consumer" | tail -5
```

### Step 12.4: Execute Pipeline via CLI

**Set up port forwarding for CLI access (REQUIRED):**
```bash
# Port forward Pipeline Service to localhost (REQUIRED for CLI commands)
# If not already running, start it with:
kubectl -n cicd port-forward svc/pipeline-service 8080:8080 &
```

**Execute a test pipeline:**
```bash
cd <PROJECT_ROOT>
./cicd run --file <PIPELINE_DIRECTORY>/<PIPELINE_FILE>
```

### Step 12.5: Monitor Pipeline Service Logs

```bash
# Monitor Pipeline Service logs in real-time
kubectl -n cicd logs deploy/pipeline-service -f --tail=200
```

**Expected log messages:**
- Pipeline execution requests received
- Jobs published to RabbitMQ (main communication method)
- Status updates received via RabbitMQ
- Database operations

### Step 12.6: Verify End-to-End Flow

```bash
# 1. Check pipeline execution in database
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c \
  "SELECT id, pipeline_name, status, run_no, created_at FROM pipeline_executions ORDER BY created_at DESC LIMIT 5;"

# 2. Check job executions
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c \
  "SELECT job_id, job_name, stage_name, status, start_time, end_time FROM job_executions ORDER BY created_at DESC LIMIT 10;"

# 3. Check RabbitMQ queue (should be empty or have pending messages)
rabbitmqadmin list queues

# 4. Check Job Executor logs
kubectl -n cicd logs deploy/job-executor -c job-executor --tail=50 | grep -i "job\|status"
```

### Step 12.7: Test Health Checks

```bash
# Check readiness probe
kubectl -n cicd get pod -l app=pipeline-service -o jsonpath='{.items[0].status.conditions[?(@.type=="Ready")].status}'
# Should output: "True"

# Check liveness probe
kubectl -n cicd get pod -l app=pipeline-service -o jsonpath='{.items[0].status.conditions[?(@.type=="Ready")].status}'
# Should output: "True"

# View pod events
kubectl -n cicd describe pod -l app=pipeline-service | grep -A 10 "Events:"
```

### Step 12.8: Test Resource Limits

```bash
# Check resource usage
kubectl -n cicd top pod -l app=pipeline-service

# Check resource requests/limits
kubectl -n cicd get pod -l app=pipeline-service -o jsonpath='{.items[0].spec.containers[0].resources}'
```

**Expected:**
- CPU usage should be within 200m-500m range
- Memory usage should be within 256Mi-512Mi range

### Step 12.9: Test Service Discovery

```bash
# Test service name resolution from Pipeline Service pod
kubectl -n cicd exec deploy/pipeline-service -- nslookup job-executor
kubectl -n cicd exec deploy/pipeline-service -- nslookup postgresql-external
kubectl -n cicd exec deploy/pipeline-service -- nslookup rabbitmq-external
```

### Step 12.10: Test Failure Recovery

```bash
# Delete the Pipeline Service pod to test restart
kubectl -n cicd delete pod -l app=pipeline-service

# Watch pod recreation
kubectl -n cicd get pods -l app=pipeline-service -w

# Verify new pod starts successfully
kubectl -n cicd logs deploy/pipeline-service --tail=100
```

---

## Related Documentation

- **[README.md](README.md)** - Complete Minikube deployment runbook
- **[Test-Guide.md](Test-Guide.md)** - This guide
