# Minikube Deployment Guide

This guide provides instructions for deploying and testing the CI/CD system in Minikube.

**⚠️ Important:** When copying scripts from this guide, make sure to:
- Copy only the content **inside** the code blocks (between ```bash and ```)
- Do **NOT** copy the markdown code block markers (```bash or ```)
- Or use the script extraction method: `sed -n '/^```bash$/,/^```$/p' "Test-Guide.md" | sed '1d;$d'`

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
echo '<POSTGRES_PASSWORD>' | sudo -S launchctl bootstrap system <POSTGRES_LAUNCHD_PATH> 2>/dev/null || echo "PostgreSQL already running or started"
```

**Start RabbitMQ:**
```bash
rabbitmq-server -detached
```

**Start MINIO (for log storage):**

Run this command:
```bash
bash /tmp/start_minio.sh
```

Or if the script doesn't exist, run:
```bash
cat > /tmp/start_minio.sh << 'EOF'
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

# Create data directory
mkdir -p ~/minio-data

# Check if MINIO is running
if ps aux | grep -v grep | grep -q "minio server"; then
  echo "MINIO is already running"
else
  echo "Starting MINIO server..."
  MINIO_ROOT_USER=minioadmin MINIO_ROOT_PASSWORD=minioadmin minio server ~/minio-data --console-address :9001 > /dev/null 2>&1 &
  MINIO_PID=$!
  sleep 5
  if ! kill -0 "$MINIO_PID" 2>/dev/null; then
    echo "Warning: MINIO process may have failed to start"
  fi
fi

# Wait for MINIO to be ready
  echo "Waiting for MINIO to be ready..."
mc alias set local http://localhost:9000 minioadmin minioadmin 2>/dev/null || true
for i in $(seq 1 30); do
  if mc admin info local > /dev/null 2>&1; then
    echo "MINIO is ready"
    break
  fi
  [ $((i % 5)) -eq 0 ] && echo "Waiting... (attempt $i/30)"
  sleep 2
done

# Create bucket and set permissions
echo "Setting up cicd-logs bucket..."
mc ls local/cicd-logs > /dev/null 2>&1 || mc mb local/cicd-logs
mc anonymous set download local/cicd-logs 2>/dev/null
echo "✅ MINIO setup complete"
EOF
chmod +x /tmp/start_minio.sh
bash /tmp/start_minio.sh
```

**Note:** 
- MINIO data is stored in the `~/minio-data/` directory, **no need to recreate it for each test**
- If MINIO is already running, the script will skip the startup step
- The bucket only needs to be created once, data will be saved in the local directory
- MINIO is used to store job execution logs. The code provides default values, so MINIO configuration is optional if MINIO is running on localhost:9000.

---

## Step 1: Build and Deploy Job Executor

Use the Makefile to automate all deployment steps:

```bash
cd <PROJECT_ROOT>
make k8s-up
```

This single command will:
1. Check prerequisites (Minikube, PostgreSQL, RabbitMQ)
2. Build Job Executor JAR
3. Build Docker image and load into Minikube
4. Apply Kubernetes manifests
5. Set up external services (PostgreSQL/RabbitMQ endpoints)
6. Wait for Job Executor pod to be ready


---

## Step 2: Start Pipeline Service

### Terminal 1: Start Pipeline Service

```bash
cd <PROJECT_ROOT>/<PIPELINE_SERVICE_DIR>
mvn spring-boot:run
```

---

## Step 3: Set Up Job Executor Port Forwarding

The Pipeline Service needs to access the Job Executor, so map the K8s service to localhost via port forwarding:

```bash
# First, check if port-forward is already running
lsof -i:8082 || jobs

# If not running, start port-forward
kubectl -n cicd port-forward svc/job-executor 8082:8082 &
```

Port forwarding runs continuously in the background and does not automatically exit. It needs to remain running so the Pipeline Service can access the Job Executor.



---

## Step 4: Execute Pipeline (Using CLI)

### Terminal 1: Execute Pipeline

You can run pipelines from any directory. The system automatically detects the Git repository from the pipeline file's location.

```bash
# Run both pipelines in parallel
./cicd run --file <PIPELINE_DIRECTORY>/<PIPELINE_FILE_1> & \
./cicd run --file <PIPELINE_DIRECTORY>/<PIPELINE_FILE_2> & \
wait
```

Or run each pipeline separately:

```bash
# Run pipeline example
./cicd run --file <PIPELINE_DIRECTORY>/<PIPELINE_FILE>
```

**Note:** You should use `workingDirectory: "/workspace"` in the pipeline YAML (not `/workspace/source`).


---

## Step 5: Check Pipeline Status

### Query by Repository

Query the status of all pipelines configured for a repository:

```bash
./cicd status --repo <GITHUB_REPO_URL>
```

**Note:** If the repository has multiple YAML files, this will return results for all pipelines in that repository.

### Query Specific Pipeline Run

There are two ways to query a specific pipeline run:

**Method 1: Using pipeline file path**

```bash
# Use absolute path
./cicd status <PIPELINE_DIRECTORY>/<PIPELINE_FILE> --run 1
```

**Note:** The system automatically detects Git information from the pipeline file's location. The Git repository is found by searching upward from the pipeline file's directory.

**Method 2: Using pipeline name**

```bash
./cicd status <PIPELINE_NAME> --run 1
```

**Note:** Method 2 finds the pipeline by name. The pipeline name comes from the `pipeline.name` field in the YAML file. For example `<PIPELINE_NAME_1>` or `<PIPELINE_NAME_2>`.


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
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "SELECT job_id, job_name, stage_name, status, start_time, end_time, log_location FROM job_executions WHERE pipeline_name IN ('<PIPELINE_NAME_1>', '<PIPELINE_NAME_2>') ORDER BY created_at DESC LIMIT 10;"

# 3. View Pipeline execution records
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "SELECT id, pipeline_name, status, run_no, created_at FROM pipeline_executions WHERE pipeline_name IN ('<PIPELINE_NAME_1>', '<PIPELINE_NAME_2>') ORDER BY created_at DESC LIMIT 5;"

# 4. Check RabbitMQ queue status (verify messages have been consumed)
rabbitmqadmin list queues
```

---

## Step 8: Test Logging Feature


### Access Logs via CLI Report

```bash
# Generate report with log links
./cicd report --pipeline <PIPELINE_NAME> --run 1

# The report should show logs: <MINIO_URL> for each job
# Example output:
# jobs:
#   - name: <JOB_NAME>
#     status: success
#     logs: http://localhost:9000/cicd-logs/logs/<PIPELINE_NAME>/1/<STAGE_NAME>/<JOB_NAME>/stdout.log
```

### Access Logs via API

```bash
# Get log links for a specific job
curl http://localhost:8080/api/pipelines/<PIPELINE_NAME>/runs/<RUN_NO>/stages/<STAGE_NAME>/jobs/<JOB_NAME>/logs

# Expected JSON response:
# {
#   "log_location": "logs/<PIPELINE_NAME>/<RUN_NO>/<STAGE_NAME>/<JOB_NAME>/",
#   "stdout_url": "http://localhost:9000/cicd-logs/logs/<PIPELINE_NAME>/<RUN_NO>/<STAGE_NAME>/<JOB_NAME>/stdout.log",
#   "stderr_url": "http://localhost:9000/cicd-logs/logs/<PIPELINE_NAME>/<RUN_NO>/<STAGE_NAME>/<JOB_NAME>/stderr.log"
# }
```

### Access Logs via MINIO Console

1. Open http://localhost:9001 in your browser
2. Login with `minioadmin` / `minioadmin`
3. Navigate to the `cicd-logs` bucket
4. Browse to `logs/{pipelineName}/{runNo}/{stageName}/{jobName}/`
5. Download or view `stdout.log` and `stderr.log`



## Step 9: Check Kubernetes Running Status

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
# View pods status
kubectl -n cicd get pods

# View all resources status
kubectl -n cicd get all

# View detailed pod information
kubectl -n cicd describe pod -l app=job-executor

# View job-executor logs
kubectl -n cicd logs deploy/job-executor -c job-executor --tail=100

# Monitor pods status in real-time
kubectl -n cicd get pods -w

# View events (understand pod status changes)
kubectl -n cicd get events --sort-by='.lastTimestamp'
```


---

## Step 10: Quick Smoke Test Using Makefile

For a complete automated smoke test that sets up the environment and runs example pipelines:

### Complete Process:

**Terminal 1: Start Pipeline Service**

```bash
cd <PROJECT_ROOT>/<PIPELINE_SERVICE_DIR>
mvn spring-boot:run
```

**Note:** The Pipeline Service runs continuously and does not automatically exit. This is normal behavior. As long as the service is running, the terminal will remain active.

**Terminal 2: Set Up Job Executor Port Forwarding**

The Pipeline Service needs to access the Job Executor. If required by the Pipeline Service configuration, map the K8s service to localhost via port forwarding:

```bash
# First, check if port-forward is already running
lsof -i:8082 || jobs

# If not running, start port-forward
kubectl -n cicd port-forward svc/job-executor 8082:8082 &
```

**Note:** Port forwarding runs continuously in the background and does not automatically exit. This is normal behavior. It needs to remain running so the Pipeline Service can access the Job Executor.

**Terminal 3: Run Smoke Test**

**Prerequisites:**

Before running the smoke test, ensure the following services are running:

1. **PostgreSQL:**
   ```bash
   # Start PostgreSQL (adjust path if needed)
   echo '<POSTGRES_PASSWORD>' | sudo -S launchctl bootstrap system <POSTGRES_LAUNCHD_PATH> 2>/dev/null || echo "PostgreSQL already running or started"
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

### Stop Pipeline Service

If the Pipeline Service is running in a terminal, you can stop it using `Ctrl+C`.

Or find and kill the process:
```bash
lsof -ti:8080 | xargs kill -9 2>/dev/null || echo "Pipeline Service not running"
```

### Stop Job Executor Port Forwarding

If port forwarding is running, find and kill the process:
```bash
lsof -ti:8082 | xargs kill -9 2>/dev/null || echo "Port-forward not running"
```

Or use an alternative method:
```bash
ps aux | grep "port-forward.*8082" | grep -v grep | awk '{print $2}' | xargs kill -9 2>/dev/null || echo "Port-forward not running"
```

### Clean Up Kubernetes Resources

```bash
cd <PROJECT_ROOT>
make k8s-down
```

This will:
- Delete all Kubernetes resources in the `cicd` namespace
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
- ✅ Pipeline Service (port 8080)
- ✅ Job Executor port forwarding (port 8082)
- ⚠️ PostgreSQL (port 5432) - **may not stop** (if running as a system service, it may automatically restart)
- ✅ RabbitMQ server (port 5672)
- ✅ RabbitMQ management UI (port 15672)
- ✅ MINIO (ports 9000, 9001)

**Important Notes:**
- **PostgreSQL**: If PostgreSQL is running as a system service via `launchctl`, this command may not stop it. Even if the process listening on port 5432 is killed, the system service manager may automatically restart PostgreSQL. To completely stop PostgreSQL, use `launchctl bootout` (see the "Stop PostgreSQL" section above).

---

## Related Documentation

- **[README.md](README.md)** - Complete Minikube deployment runbook
- **[Di's Guide.md](Di's Guide.md)** - Personal deployment guide with specific configurations
