# CI/CD Pipeline Testing Guide

This guide will walk you through testing the complete CI/CD project flow, including Pipeline Service, Job Executor, RabbitMQ, and PostgreSQL.

## Quick Cleanup: Release All Ports (Start Fresh)

**⚠️ Warning: This command will stop all processes using these ports, including PostgreSQL and RabbitMQ. You will need to restart these services after execution.**

```bash
# Release all ports (8080, 8082, 5432, 5672, 15672)
lsof -ti:8080 -ti:8082 -ti:5432 -ti:5672 -ti:15672 | xargs kill -9 2>/dev/null || echo "No processes to release"
```

### Clean Up Kubernetes Resources (Optional)

If previous tests left resources behind, you can clean up and redeploy:

```bash
# Delete job-executor deployment (will be recreated)
kubectl -n cicd delete deployment job-executor

# Or clean up the entire namespace (Note: This will delete all resources)
# kubectl delete namespace cicd
# kubectl create namespace cicd
```

## Prerequisites

### Quick Check All Service Status

**If services are not running, start them first:**

```bash
minikube start

# PostgreSQL
# Replace <POSTGRESQL_PASSWORD> with your PostgreSQL sudo password
# Replace <POSTGRESQL_LAUNCHD_PATH> with your PostgreSQL LaunchDaemon path
echo '<POSTGRESQL_PASSWORD>' | sudo -S launchctl bootstrap system <POSTGRESQL_LAUNCHD_PATH> 2>/dev/null || echo "PostgreSQL already running or started"

# RabbitMQ
rabbitmq-server -detached
```

Run the following command to check all service status:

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

## Step 1: Build and Deploy Job Executor

### 1.1 Build Application JAR

```bash
cd <PROJECT_ROOT>
mvn clean package -DskipTests -pl cicd-job-executor-service -am
```

### 1.2 Build Docker Image

```bash
eval $(minikube docker-env)
docker build -t cicd-job-executor:local cicd-job-executor-service
```

### 1.3 Deploy Job Executor

```bash
cd deploy/minikube
kubectl apply -f namespace.yaml
kubectl apply -f config.yaml
kubectl apply -f job-executor.yaml
```

### 1.4 Set Up External Services

```bash
cd <PROJECT_ROOT>/deploy/minikube
./setup-external-services.sh
```

**Note:** This script must be executed from the `deploy/minikube/` directory.

---

## Step 2: Build CLI

```bash
cd <PROJECT_ROOT>
mvn clean package -DskipTests -pl cicd-cli -am
```

---

## Step 3: Start Pipeline Service

### 3.1 Set Up Job Executor Port-Forward

Pipeline Service needs to access Job Executor, so we need to map the K8s service to local via port-forward:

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
java -jar cicd-cli/target/cicd-cli-*.jar run --file <PIPELINE_FILE_PATH>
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
# Pipeline Service creates a complete execution record chain: pipeline → stage → job
# PAGER=cat disables pager to avoid repeated table headers
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "SELECT job_id, job_name, status, start_time, end_time FROM job_executions WHERE pipeline_name = '<PIPELINE_NAME>' ORDER BY created_at DESC LIMIT 10;"

# 3. View Pipeline execution records
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c "SELECT id, pipeline_name, status, run_number, created_at FROM pipeline_executions WHERE pipeline_name = '<PIPELINE_NAME>' ORDER BY created_at DESC LIMIT 5;"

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

## Step Execution Instructions: Which Steps Need to Be Executed Each Time?

### Initial Complete Setup (Execute All Steps)

Execute all steps for the first-time setup or when code/configuration changes.

### Daily Testing (No Code/Configuration Changes)

**Steps that must be executed each time:**
- **Step 3.1**: Set up Job Executor port-forward (if not running)
- **Step 3.2**: Start Pipeline Service (if not running)
- **Step 4**: Execute Pipeline (this is the actual test)

**Steps that don't need to be executed each time:**
- **Step 1.1** (Build JAR): Only needed when Job Executor code changes
- **Step 1.2** (Build image): Only needed when Job Executor code changes
- **Step 1.3** (Deploy): `kubectl apply` is idempotent, no need to repeat if configuration hasn't changed
- **Step 1.4** (External services): Only needed after Minikube restart (IP may change)
- **Step 2** (Build CLI): Only needed when CLI code changes

### After Minikube Restart

After Minikube restart, you need to execute:
- **Step 1.4**: `cd deploy/minikube && ./setup-external-services.sh` (update IP address)
- **Step 3.1**: Re-set up port-forward (if previous process has ended)


