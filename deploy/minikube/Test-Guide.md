# Minikube Deployment Guide

This guide provides instructions for deploying and testing the CI/CD system in Minikube.

## Prerequisites

### Start Required Services

**Start Docker Desktop:**
```bash
open -a Docker
```

**⚠️ Important:** Minikube uses the `docker` driver, which requires Docker daemon to be running. Please ensure Docker Desktop is started and fully ready (Docker icon in status bar shows Docker is running).

**Start PostgreSQL:**
```bash
# Start PostgreSQL (adjust path if needed)
echo '<SUDO_PASSWORD>' | sudo -S launchctl bootstrap system <POSTGRES_LAUNCHD_PATH> 2>/dev/null || echo "PostgreSQL already running or started"
```

**Start RabbitMQ:**
```bash
rabbitmq-server -detached
```

---

## Step 1: Build and Deploy Job Executor

Use the Makefile to automate all deployment steps:

```bash
cd <PROJECT_ROOT>
make k8s-up
```

This single command will:
1. Check prerequisites (Minikube, PostgreSQL, RabbitMQ)
2. Build the Job Executor JAR
3. Build Docker image and load to Minikube
4. Apply Kubernetes manifests
5. Set up external services (PostgreSQL/RabbitMQ endpoints)
6. Wait for Job Executor pod to be ready


---


## Step 2: Start Pipeline Service

### Terminal 1: Start Pipeline Service

```bash
cd <PROJECT_ROOT>/cicd-pipeline-service
mvn spring-boot:run
```

---

## Step 3: Set Up Job Executor Port-Forward

Pipeline Service needs to access Job Executor, so map the K8s service to local via port-forward:

```bash
# First, check if port-forward is already running
lsof -i:8082 || jobs

# If not running, start port-forward
kubectl -n cicd port-forward svc/job-executor 8082:8082 &
```

The port-forward runs continuously in the background and won't exit automatically. It needs to stay running so Pipeline Service can access Job Executor.



---

## Step 4: Execute Pipeline (Using CLI)

### Terminal 1: Execute Pipeline

You can run the pipeline from any directory. The system automatically detects the Git repository from the pipeline file's location.

```bash
# Run multiple pipelines in parallel (replace with your own pipeline file names)
./cicd run --file <TEST_PROJECT_PATH>/.pipelines/your-pipeline-1.yaml & \
./cicd run --file <TEST_PROJECT_PATH>/.pipelines/your-pipeline-2.yaml & \
./cicd run --file <TEST_PROJECT_PATH>/.pipelines/your-pipeline-3.yaml & \
wait
```

Or run them separately:

```bash
./cicd run --file <TEST_PROJECT_PATH>/.pipelines/your-pipeline.yaml
```

**Note:** You should use `workingDirectory: "/workspace"` (not `/workspace/source`) in your pipeline YAML.


---

## Step 5: Check Pipeline Status

### Query by Repository

Query status for all pipelines configured for a repository:

```bash
./cicd status --repo <REPO_URL>
```

**Note:** If a repository has multiple YAML files, this returns results for all pipelines in that repository.

### Query Specific Pipeline Run

There are two methods to query a specific pipeline run:

**Method 1: Using pipeline file path**

```bash
# Use absolute path (replace with your own pipeline file name)
./cicd status <TEST_PROJECT_PATH>/.pipelines/your-pipeline.yaml --run <RUN_NUMBER>
```

**Note:** The system automatically detects Git information from the pipeline file's location. The Git repository is found by searching upward from the pipeline file's directory.

**Method 2: Using pipeline name**

```bash
./cicd status <PIPELINE_NAME> --run <RUN_NUMBER>
```

**Note:** Method 2 finds the pipeline by name. The pipeline name comes from the `pipeline.name` field in the YAML file. If `<PIPELINE_NAME>` is a separate repository, the system looks it up by name in the database.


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

**Expected behavior:**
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
PGPASSWORD=<DB_PASSWORD> PAGER=cat psql -h localhost -U <DB_USER> -d <DB_NAME> -c "SELECT job_id, job_name, status, start_time, end_time FROM job_executions WHERE pipeline_name = '<PIPELINE_NAME>' ORDER BY created_at DESC LIMIT 10;"

# 3. View Pipeline execution records
PGPASSWORD=<DB_PASSWORD> PAGER=cat psql -h localhost -U <DB_USER> -d <DB_NAME> -c "SELECT id, pipeline_name, status, run_no, created_at FROM pipeline_executions WHERE pipeline_name = '<PIPELINE_NAME>' ORDER BY created_at DESC LIMIT 5;"

# 4. Check RabbitMQ queue status (verify messages have been consumed)
rabbitmqadmin list queues
```

---

## Step 8: Check Kubernetes Running Status

### Method 1: Using Kubernetes Dashboard (Web UI)

Enable and start Dashboard:

```bash
minikube addons enable dashboard
minikube dashboard
```

Dashboard will automatically open in your browser, where you can view:
- Pods, Deployments, Services status
- Resource usage (CPU, memory)
- Real-time logs
- Events and configuration information

**Important:** Select the `cicd` namespace in the Dashboard to see the Job Executor resources.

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

## Step 9: Quick Smoke Test with Makefile

For a complete automated smoke test that sets up the environment and runs a sample pipeline:

### Complete Process:

**Terminal 1: Start Pipeline Service**

```bash
cd <PROJECT_ROOT>/cicd-pipeline-service
mvn spring-boot:run
```

**Note:** The Pipeline Service runs continuously and will not exit automatically. This is normal behavior. The terminal will remain active as long as the service is running.

**Terminal 2: Set Up Job Executor Port-Forward**

Pipeline Service needs to access Job Executor. If required by Pipeline Service configuration, map the K8s service to local via port-forward:

```bash
# First, check if port-forward is already running
lsof -i:8082 || jobs

# If not running, start port-forward
kubectl -n cicd port-forward svc/job-executor 8082:8082 &
```

**Note:** The port-forward runs continuously in the background and won't exit automatically. This is normal behavior. It needs to stay running so Pipeline Service can access Job Executor.

**Terminal 3: Run Smoke Test**

**Prerequisites:**

Before running the smoke test, ensure the following services are running:

1. **PostgreSQL:**
   ```bash
   # Start PostgreSQL (adjust path if needed)
   echo '<SUDO_PASSWORD>' | sudo -S launchctl bootstrap system <POSTGRES_LAUNCHD_PATH> 2>/dev/null || echo "PostgreSQL already running or started"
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
   ⚠️ **Important:** Minikube uses the `docker` driver, which requires Docker daemon to be running. Please ensure Docker Desktop is started and fully ready (Docker icon in status bar shows Docker is running).

**Run the smoke test:**

```bash
cd <PROJECT_ROOT>
make k8s-smoke
```

**Note:** `make k8s-smoke` automatically runs `make k8s-up` to set up the environment before running the smoke test. You don't need to run `make k8s-up` separately.

**To run smoke test only** (assuming environment is already set up with `make k8s-up`):
```bash
cd <PROJECT_ROOT>
make k8s-smoke-only
```

---

## Quick Cleanup

When you need to clean up the environment and start testing from scratch, use the following commands:

### Stop Pipeline Service

If Pipeline Service is running in a terminal, you can stop it with `Ctrl+C`.

Or find and kill the process:
```bash
lsof -ti:8080 | xargs kill -9 2>/dev/null || echo "Pipeline Service not running"
```

### Stop Job Executor Port-Forward

If port-forward is running, find and kill the process:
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
- Release ports 8080 and 8082 (used by services)
- Clean up deployments, services, configmaps, and secrets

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

Find and stop RabbitMQ gracefully:
```bash
rabbitmqctl stop
```

Or force kill:
```bash
lsof -ti:5672,15672 | xargs kill -9 2>/dev/null || echo "RabbitMQ not running"
```

### Release All Ports at Once

**⚠️ Warning:** The following command will forcefully stop processes listening on the specified ports. Please note:

```bash
# Release all ports (8080, 8082, 5432, 5672, 15672)
lsof -ti:8080 -ti:8082 -ti:5432 -ti:5672 -ti:15672 | xargs kill -9 2>/dev/null || echo "No processes to release"
```

**This command will stop:**
- ✅ Pipeline Service (port 8080)
- ✅ Job Executor port-forward (port 8082)
- ⚠️ PostgreSQL (port 5432) - **May not stop** (if running as system service, it may auto-restart)
- ✅ RabbitMQ server (port 5672)
- ✅ RabbitMQ Management UI (port 15672)

**Important Notes:**
- **PostgreSQL**: If PostgreSQL is running as a system service via `launchctl`, this command may not stop it. Even if the process listening on port 5432 is killed, the system service manager may automatically restart PostgreSQL. To completely stop PostgreSQL, use `launchctl bootout` (see "Stop PostgreSQL" section above).

---

## Related Documentation

- **[Test-Guide.md](Test-Guide.md)** - Testing workflows and smoke tests
- **[Di's Guide.md](Di's Guide.md)** - Personal deployment guide with specific configurations
