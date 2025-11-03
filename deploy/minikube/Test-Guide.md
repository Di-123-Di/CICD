# CI/CD Pipeline Testing Guide

This guide walks you through testing the complete CI/CD project flow using the Makefile for automation, including Pipeline Service, Job Executor, RabbitMQ, and PostgreSQL.

## Prerequisites

### Start Required Services

**Start PostgreSQL:**
```bash
# Replace <POSTGRESQL_PASSWORD> with your PostgreSQL sudo password
# Replace <POSTGRESQL_LAUNCHD_PATH> with your PostgreSQL LaunchDaemon path
echo '<POSTGRESQL_PASSWORD>' | sudo -S launchctl bootstrap system <POSTGRESQL_LAUNCHD_PATH> 2>/dev/null || echo "PostgreSQL already running or started"
```

**Start RabbitMQ:**
```bash
rabbitmq-server -detached
```

**Start Minikube (Optional):**
```bash
minikube start
```

**Note:** `make k8s-up` will automatically start Minikube if it's not running, so manual startup is optional. If Minikube is already running, `make k8s-up` will detect and use the existing instance.

### Check Service Status

Run the following command to verify all services are running:

```bash
echo "=== Service Status Check ==="
echo ""
echo "1. Minikube:"
if minikube status >/dev/null 2>&1; then
  echo "  ✅ Minikube is running"
else
  echo "  ❌ Minikube is not running - Run: minikube start"
fi
echo ""
echo "2. PostgreSQL:"
if PGPASSWORD=cicd_password psql -h localhost -U cicd_user -d postgres -c "SELECT 1;" >/dev/null 2>&1; then
  echo "  ✅ PostgreSQL is running"
else
  echo "  ❌ PostgreSQL is not running - Start PostgreSQL service"
fi
echo ""
echo "3. RabbitMQ:"
if lsof -i :5672 >/dev/null 2>&1; then
  echo "  ✅ RabbitMQ is running"
else
  echo "  ❌ RabbitMQ is not running - Run: rabbitmq-server -detached"
fi
echo ""
echo "4. kubectl:"
if kubectl version --client >/dev/null 2>&1; then
  echo "  ✅ kubectl is installed"
else
  echo "  ❌ kubectl is not installed"
fi
echo ""
echo "5. rabbitmqadmin:"
if rabbitmqadmin --version >/dev/null 2>&1; then
  echo "  ✅ rabbitmqadmin is available"
else
  echo "  ⚠️  rabbitmqadmin is not available (may need to enable management plugin)"
fi
```

**Note on Section 3 vs Section 5:**
- **Section 3 (RabbitMQ)**: Checks if the **RabbitMQ server** is running and listening on port 5672.
- **Section 5 (rabbitmqadmin)**: Checks if the **rabbitmqadmin client tool** is installed and available.
- **Difference**: The RabbitMQ server and the rabbitmqadmin tool are separate. The server can run without the admin tool, and the admin tool requires the RabbitMQ management plugin to be enabled on the server.

---

## Quick Start: Automated Setup and Test

The easiest way to set up the environment is using the Makefile:

```bash
cd <PROJECT_ROOT>

# Set up the entire K8s environment
make k8s-up
```

For detailed testing workflows and smoke test instructions, continue reading below.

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

**Verify deployment:**
```bash
kubectl -n cicd get pods -l app=job-executor
```

**Note:** If you need to check prerequisites manually, use:
```bash
make check-prerequisites
```

For detailed deployment instructions, see [README.md](README.md).

---

## Step 2: Build CLI

Build the CLI (only needed when CLI code changes):

```bash
cd <PROJECT_ROOT>
mvn clean package -DskipTests -pl cicd-cli -am
```

---

## Step 3: Start Pipeline Service

### 3.1 Set Up Job Executor Port-Forward

Pipeline Service needs to access Job Executor, so map the K8s service to local via port-forward:

```bash
kubectl -n cicd port-forward svc/job-executor 8082:8082 &
```

**Note:** The port-forward runs continuously in the background and won't exit automatically. This is normal behavior. It needs to stay running so Pipeline Service can access Job Executor.

### 3.2 Start Pipeline Service

```bash
cd <PROJECT_ROOT>/cicd-pipeline-service
mvn spring-boot:run
```

**Note:** The Pipeline Service runs continuously and will not exit automatically. This is normal behavior. The terminal will remain active as long as the service is running.

Pipeline Service runs by default on `http://localhost:8080` (check startup logs to confirm the port).

**Note:** Pipeline Service needs to connect to:
- PostgreSQL: `localhost:5432/cicd_db`
- RabbitMQ: `localhost:5672`
- Job Executor: `http://localhost:8082/job-executor` (via port-forward)

---

## Step 4: Execute Pipeline (Using CLI)

### Terminal 1: Execute Pipeline

```bash
cd <PROJECT_ROOT>
./cicd run --file <PIPELINE_FILE_PATH>
```

**Note:** CLI connects to Pipeline Service at `http://localhost:8080` by default. Make sure Pipeline Service is running.

---

## Terminal 2: Monitor Logs

### Monitor Job Executor Service Logs

```bash
kubectl -n cicd logs deploy/job-executor -c job-executor -f --tail=200
```

### Optional: Monitor Docker (DinD) Container Logs

If you need to view DinD (Docker-in-Docker) container logs:

```bash
kubectl -n cicd logs deploy/job-executor -c dind -f --tail=200
```

**Notes:**
- Job Executor contains two containers: `job-executor` (main service) and `dind` (Docker daemon)
- Usually, you only need to check the `job-executor` container logs, as they contain the main job execution information

---

## Terminal 3: Verify Results

```bash
# 1. Extract job execution status and exit codes from logs
kubectl -n cicd logs deploy/job-executor -c job-executor | grep -i "exit code\|completed\|status"

# 2. Query execution records in database (verify complete flow)
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "SELECT job_id, job_name, status, start_time, end_time FROM job_executions WHERE pipeline_name = '<PIPELINE_NAME>' ORDER BY created_at DESC LIMIT 10;"

# 3. View Pipeline execution records
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "SELECT id, pipeline_name, status, run_no, created_at FROM pipeline_executions WHERE pipeline_name = '<PIPELINE_NAME>' ORDER BY created_at DESC LIMIT 5;"

# 4. Check RabbitMQ queue status (verify messages have been consumed)
rabbitmqadmin list queues
```

---

## Terminal 4: Check Kubernetes Running Status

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

# View detailed pod information (replace <pod-name> with actual pod name)
kubectl -n cicd describe pod <pod-name>

# View job-executor logs
kubectl -n cicd logs deploy/job-executor -c job-executor --tail=100

# Monitor pods status in real-time
kubectl -n cicd get pods -w

# View events (understand pod status changes)
kubectl -n cicd get events --sort-by='.lastTimestamp'
```

**View job containers during job execution:**

```bash
# View running job containers (only visible during job execution)
kubectl -n cicd exec deploy/job-executor -c dind -- docker ps
```

---

## Quick Smoke Test with Makefile

For a complete automated smoke test that sets up the environment and runs a sample git-clone pipeline:

### Complete Process:

**Terminal 1: Start Pipeline Service**

```bash
cd <PROJECT_ROOT>/cicd-pipeline-service
mvn spring-boot:run
```

**Note:** The Pipeline Service runs continuously and will not exit automatically. This is normal behavior. The terminal will remain active as long as the service is running.

**Terminal 2: (Optional) Set Up Job Executor Port-Forward**

Pipeline Service needs to access Job Executor. If required by Pipeline Service configuration, map the K8s service to local via port-forward:

```bash
kubectl -n cicd port-forward svc/job-executor 8082:8082 &
```

**Note:** The port-forward runs continuously in the background and won't exit automatically. This is normal behavior. It needs to stay running so Pipeline Service can access Job Executor.

**Terminal 3: Run Smoke Test**

```bash
cd <PROJECT_ROOT>
make k8s-smoke
```

This command will:
1. Run `make k8s-up` to set up the environment (if not already done)
2. Check if Pipeline Service is running
3. Create and execute a sample git-clone pipeline
4. Monitor pipeline execution
5. Tail Job Executor logs
6. Clean up the sample pipeline file

**Prerequisites:**
- PostgreSQL and RabbitMQ must be running locally
- Minikube must be started

**To run smoke test only** (assuming environment is already set up with `make k8s-up`):
```bash
make k8s-smoke-only
```

---

## Step Execution Instructions: Which Steps Need to Be Executed Each Time?

### Initial Complete Setup

**Recommended approach:**
```bash
make k8s-up
```

This sets up everything needed for Job Executor deployment.

### Daily Testing (No Code/Configuration Changes)

**Steps that must be executed each time:**
- **Step 3.1**: Set up Job Executor port-forward (if not running)
- **Step 3.2**: Start Pipeline Service (if not running)
- **Step 4**: Execute Pipeline (this is the actual test)

**Steps that don't need to be executed each time:**
- **Step 1** (Build and Deploy): Only needed when Job Executor code changes. Use `make k8s-up` to rebuild and redeploy.
- **Step 2** (Build CLI): Only needed when CLI code changes

### After Minikube Restart

**Recommended approach:**
```bash
make k8s-up  # This will automatically update external services endpoints
```

This will rebuild and redeploy everything, ensuring external services are properly configured after Minikube restart.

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

### Stop PostgreSQL

If PostgreSQL was started via launchctl:
```bash
sudo launchctl bootout system <POSTGRESQL_LAUNCHD_PATH>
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

**After execution, you need to restart:**
- PostgreSQL (if stopped): Start PostgreSQL service manually
- RabbitMQ: `rabbitmq-server -detached`

---

## Related Documentation

- **[README.md](README.md)** - Complete Minikube deployment runbook with detailed configuration, troubleshooting, and verification steps
- **[GETTING_STARTED.md](../../GETTING_STARTED.md)** - Quick start guide for local development
- **[TROUBLESHOOTING.md](../../TROUBLESHOOTING.md)** - Common issues and solutions
