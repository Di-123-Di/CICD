# Minikube Deployment (DinD Sidecar + Job Executor)

This runbook provides step-by-step instructions for deploying the Job Executor into Minikube with:
- Docker-in-Docker (DinD) as a sidecar container in the same Pod (for running job containers)
- Local PostgreSQL and local RabbitMQ via Kubernetes Services/Endpoints

**For a step-by-step testing guide with MINIO log storage setup, see [Test-Guide.md](Test-Guide.md).**

## Architecture (Mermaid)

```mermaid
flowchart TB
  %% === Local Mac ===
  subgraph Local_Mac[Local Mac]
    CLI[cicd CLI]
    PS[Pipeline Service :8080]
    PG[(PostgreSQL :5432)]
    RMQ[(RabbitMQ :5672<br/>cicd.job.queue)]
  end

  %% === Minikube Cluster ===
  subgraph Minikube[Minikube Cluster]
    subgraph NS[cicd namespace]
      subgraph JE_Pod["Pod: job-executor"]
        subgraph JE_Container["job-executor container :8082"]
          direction TB
          JE_App[Job Executor Application]
          subgraph Consumers["Concurrent Consumers<br/>(6-10 threads)"]
            C1[Consumer 1]
            C2[Consumer 2]
            C3[Consumer 3]
            C4[Consumer ...]
            C5[Consumer N]
          end
        end
        DIND["dind sidecar :2375<br/>(Docker daemon)"]
        subgraph Job_Containers["Job Containers<br/>(Parallel Execution)"]
          JC1[Job Container 1]
          JC2[Job Container 2]
          JC3[Job Container ...]
          JCN[Job Container N]
        end
      end
      SVC_PG["Service: postgresql-external<br/>(ClusterIP)"]
      SVC_RMQ["Service: rabbitmq-external<br/>(ClusterIP)"]
    end
  end

  %% === Endpoints (Host IP Mapping) ===
  SVC_PG ---|Endpoints → Host IP| PG
  SVC_RMQ ---|Endpoints → Host IP| RMQ

  %% === RabbitMQ Queue to Consumers ===
  RMQ -->|AMQP Messages| SVC_RMQ
  SVC_RMQ -->|Concurrent Consumption| Consumers
  C1 -->|Process Job| JE_App
  C2 -->|Process Job| JE_App
  C3 -->|Process Job| JE_App
  C4 -->|Process Job| JE_App
  C5 -->|Process Job| JE_App

  %% === Job Executor uses sidecar Docker ===
  JE_App <-->|DOCKER_HOST=tcp://localhost:2375| DIND
  DIND -->|Create & Run| Job_Containers

  %% === In-cluster Access ===
  JE_App -->|JDBC| SVC_PG
  JE_App -->|Status Updates| SVC_PG

  %% === Local Components ===
  CLI -->|HTTP| PS
  PS -->|JDBC| PG
  PS -->|Publish Jobs| RMQ

  %% === Optional Port Forward for Debug ===
  PS -.->|optional port-forward :8082 → svc/job-executor| JE_App
```

Key points:
- **Job Executor runs in Minikube with a DinD sidecar**; it launches job containers via `DOCKER_HOST=tcp://localhost:2375`.
- **Concurrent execution**: Job Executor has 6-10 concurrent RabbitMQ consumers (configurable), enabling parallel job execution within a single pod.
- **Multiple pipelines support**: Multiple pipelines can push jobs to RabbitMQ simultaneously, and jobs from different pipelines can execute in parallel.
- **Dependency handling**: Jobs within the same pipeline are submitted level by level, with Pipeline Service waiting for each level to complete before submitting the next level.
- **PostgreSQL/RabbitMQ run on the host (Mac)**. They are exposed to the cluster via Services `postgresql-external`/`rabbitmq-external` with Endpoints pointing to the host IP (configured by `setup-external-services.sh`).
- **Pipeline Service and CLI run locally**, talking to local DB/RabbitMQ. Pipeline Service can optionally port-forward to reach Job Executor for health/debug.

**Note**: 
- DinD runs as a sidecar alongside job-executor in the same Pod, using `DOCKER_HOST=tcp://localhost:2375` for low-latency communication.
- The concurrent consumer configuration (6-10 consumers) allows multiple jobs to execute simultaneously, improving throughput for pipelines with parallel jobs.

**This guide works from a clean Minikube installation.** All steps are designed to be executed sequentially from scratch.

## Prerequisites

- Minikube installed. If not installed, follow this [Minikube Installation Guide](https://devopscube.com/minikube-mac/).
- kubectl configured
- Docker (for building images)
- PostgreSQL and RabbitMQ running locally on your Mac (see Section 4 for configuration)
- MINIO running locally on your Mac (for log storage, see [Test-Guide.md](Test-Guide.md) for setup)
- Maven (for building the Job Executor JAR)

## 1) Start Minikube

**For a clean start**, delete any existing Minikube cluster and create a new one:

```bash
minikube delete  # Remove existing cluster
```

If you already have a cluster, use its driver. Example with qemu2:

```bash
minikube start --driver=qemu2
kubectl config use-context minikube
kubectl get nodes
```

If you prefer docker driver, delete/recreate (optional):

```bash
minikube delete
minikube start --driver=docker --cpus=4 --memory=4096
kubectl config use-context minikube
```

**Create namespace:**

```bash
kubectl create namespace cicd || true
```

**Verify Minikube is running:**
```bash
minikube status
kubectl get nodes
```

## 2) Deploy Services

### Option A: Using Docker Hub Images (Recommended - Fast, No Build Required) ⚡

**This is the fastest way to deploy - avoids the 3-5 minute image build time in Minikube!**

```bash
# Using Makefile (easiest)
make k8s-up-dockerhub

# Or with custom Docker Hub username/version
DOCKERHUB_USERNAME=your-username IMAGE_VERSION=v1.0.0 make k8s-up-dockerhub

# Or using the script directly
./scripts/deploy-k8s-with-dockerhub.sh tb-cicd latest
```

**Benefits:**
- ✅ **No build required** - Images are pulled from Docker Hub
- ✅ **Fast deployment** - Saves 3-5 minutes compared to local build
- ✅ **Consistent** - Same images work across different machines
- ✅ **Easy updates** - Just change IMAGE_VERSION to use different versions

### Option B: Build Images Locally (For Development)

**Prerequisites:** Ensure you have built the Job Executor JAR first:

```bash
cd <PROJECT_ROOT>
mvn clean package -DskipTests -pl cicd-job-executor-service -am
mvn clean package -DskipTests -pl cicd-pipeline-service -am
```

**Build directly into Minikube's Docker daemon:**

```bash
eval $(minikube docker-env)
docker build -t cicd-job-executor:local cicd-job-executor-service
docker build -t cicd-pipeline-service:local cicd-pipeline-service
```

**Note:** This takes 3-5 minutes on first build. Use Option A for faster deployment.

## 3) Apply Kubernetes manifests

**Apply all manifests in order:**

```bash
cd deploy/minikube

kubectl apply -f namespace.yaml
kubectl apply -f config.yaml
kubectl apply -f external-services.yaml
kubectl apply -f job-executor.yaml

kubectl -n cicd rollout status deploy/job-executor
```

**Note:** The `external-services.yaml` must be applied before `job-executor.yaml` to ensure Services and Endpoints exist when the Job Executor starts.

- `job-executor.yaml` deploys both the job-executor service and DinD as sidecar containers in the same Pod
  - DinD container runs with `privileged: true` and exposes Docker API on port 2375
  - Job-executor sets `DOCKER_HOST=tcp://localhost:2375` to communicate with the sidecar DinD
- `config.yaml` points DB and RabbitMQ to Kubernetes Services (`postgresql-external` and `rabbitmq-external`)
  - These services expose your local PostgreSQL and RabbitMQ instances to Kubernetes pods
  - The setup script automatically resolves the host IP and configures the endpoints

## 4) Configure PostgreSQL and RabbitMQ for Kubernetes Access

This setup uses Kubernetes Services to expose your local PostgreSQL and RabbitMQ instances to pods running in Minikube. This approach handles dynamic Minikube IP changes automatically.

### Step 4.1: Ensure PostgreSQL and RabbitMQ are running locally

**PostgreSQL:**
- Ensure PostgreSQL is running on your Mac
- Configure it to listen on all interfaces:
  - Edit `postgresql.conf` (path varies, e.g., `/opt/homebrew/var/postgresql@16/postgresql.conf`):
    ```
    listen_addresses = '*'
    ```
  - Edit `pg_hba.conf` (same directory) to allow connections. Add a permissive rule for testing:
    ```
    host all all 0.0.0.0/0 md5
    ```
    **Note**: For production, restrict to specific IP ranges. For local development with Minikube, this works but is less secure.
  - Restart PostgreSQL:
    ```bash
    brew services restart postgresql@16   # or your installed version
    ```

**RabbitMQ:**
- Ensure RabbitMQ is running on your Mac
- Configure it to listen on all interfaces:
  - Edit `/opt/homebrew/etc/rabbitmq/rabbitmq.conf`:
    ```
    listeners.tcp.default = 0.0.0.0:5672
    loopback_users.guest = false
    # optional UI
    management.tcp.port = 15672
    ```
  - Restart RabbitMQ:
    ```bash
    brew services restart rabbitmq
    ```
  - Ensure user/permissions (example user: `admin`/`admin`, vhost `/`):
    ```bash
    rabbitmqctl add_user admin admin || true
    rabbitmqctl set_user_tags admin administrator
    rabbitmqctl set_permissions -p / admin ".*" ".*" ".*"
    ```

### Step 4.2: Set up Kubernetes Services for external endpoints

Run the setup script to create Kubernetes Services and Endpoints that point to your local PostgreSQL and RabbitMQ:

```bash
cd deploy/minikube
./setup-external-services.sh
```

This script:
- Automatically detects the host IP that Minikube can reach
- Creates Kubernetes Services (`postgresql-external` and `rabbitmq-external`)
- Creates Endpoints that point to your Mac's PostgreSQL and RabbitMQ
- Handles dynamic Minikube IP changes (run again if Minikube IP changes)

**If Minikube IP changes** (e.g., after `minikube stop` and `minikube start`), simply run the setup script again:

```bash
./setup-external-services.sh
```

### Step 4.3: Verify connections

Manually verify the setup:

**Check services and endpoints:**
```bash
kubectl -n cicd get svc postgresql-external rabbitmq-external
kubectl -n cicd get endpoints postgresql-external rabbitmq-external
```

**Test PostgreSQL connection:**
```bash
kubectl -n cicd run psql-test --rm -it --image=postgres:16 --restart=Never \
  --env="PGPASSWORD=cicd_password" -- \
  psql -h postgresql-external -U cicd_user -d cicd_db -c 'SELECT 1'
```

**Test RabbitMQ connection:**
```bash
kubectl -n cicd run rabbitmq-test --rm -it --image=nicolaka/netshoot --restart=Never -- \
  nc -zv rabbitmq-external 5672
```

### Configuration Details

The `config.yaml` uses Kubernetes service names (resolved via DNS within the cluster):
- `SPRING_DATASOURCE_URL=jdbc:postgresql://postgresql-external:5432/cicd_db?options=-c%20timezone%3DUTC`
- `RABBITMQ_HOST=rabbitmq-external`
- `RABBITMQ_PORT=5672`
- Credentials are stored in Secrets (see `config.yaml` for `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD`, etc.)

**Benefits of this approach:**
- No manual IP range configuration in `pg_hba.conf` needed
- Automatically handles Minikube IP changes (just re-run setup script)
- Uses stable Kubernetes service names instead of changing host IPs
- Works consistently across different Minikube drivers

### Optional: Git access token

If your repo requires authentication, set `GIT_TOKEN` in the Secret and the deployment will expose it as an env var:

1) Edit `deploy/minikube/config.yaml` Secret section and set:
```
stringData:
  GIT_TOKEN: "<your-token>"
```
2) Apply and restart:
```
kubectl apply -f deploy/minikube/config.yaml
kubectl -n cicd rollout restart deploy/job-executor
```
3) Use it in job scripts (example):
```
"script": [
  "git config --global url.https://$GIT_TOKEN@github.com.insteadOf https://github.com",
  "git clone https://github.com/org/repo.git /workspace && cd /workspace && echo ok"
]
```

## 5) Verify Connections and Test Database Operations

### 5.1: Verify Services and Endpoints

Check that Kubernetes services and endpoints are properly configured:

```bash
kubectl -n cicd get svc postgresql-external rabbitmq-external
kubectl -n cicd get endpoints postgresql-external rabbitmq-external
```

Verify endpoints point to your Mac's IP address.

### 5.2: Test PostgreSQL Connection

Test basic connectivity:

```bash
kubectl -n cicd run psql-test --rm -it --image=postgres:16 --restart=Never \
  --env="PGPASSWORD=cicd_password" -- \
  psql -h postgresql-external -U cicd_user -d cicd_db -c 'SELECT 1'
```

Test database write/read operations:

```bash
kubectl -n cicd run psql-write-test --rm -it --image=postgres:16 --restart=Never \
  --env="PGPASSWORD=cicd_password" -- \
  psql -h postgresql-external -U cicd_user -d cicd_db -c \
  "CREATE TABLE IF NOT EXISTS test_table (id SERIAL PRIMARY KEY, data TEXT); \
   INSERT INTO test_table (data) VALUES ('test'); \
   SELECT * FROM test_table;"
```

### 5.3: Test RabbitMQ Connection

```bash
kubectl -n cicd run rabbitmq-test --rm -it --image=nicolaka/netshoot --restart=Never -- \
  nc -zv rabbitmq-external 5672
```

### 5.4: Verify Job Executor Deployment

View DinD sidecar logs (in the same Pod as job-executor):

```bash
kubectl -n cicd logs deploy/job-executor -c dind --tail=100
```

View Job Executor logs:

```bash
kubectl -n cicd logs deploy/job-executor -c job-executor --tail=100
```

View all container logs together:

```bash
kubectl -n cicd logs deploy/job-executor --tail=100
```

Check Job Executor health endpoint:

```bash
kubectl -n cicd port-forward svc/job-executor 8082:8082 &
curl -f http://localhost:8082/job-executor/api/jobs/health || true
kill %1  # Stop port-forward
```

### 5.5: Verify RabbitMQ Consumer Connection

Check if the job-executor successfully connects to RabbitMQ by examining logs:

```bash
kubectl -n cicd logs deploy/job-executor -c job-executor | grep -i rabbitmq
```

Look for messages like:
- "Connected to RabbitMQ"
- "Listening on queue: cicd.job.queue"
- No connection errors

### 5.6: Verify DinD Connectivity

Since DinD runs as a sidecar container, verify that job-executor can communicate with it:

**Check DinD container is running:**
```bash
kubectl -n cicd get pods -l app=job-executor -o jsonpath='{.items[0].spec.containers[*].name}'
# Should show: job-executor dind
```

**Test Docker API connectivity from job-executor to DinD:**
```bash
kubectl -n cicd exec deploy/job-executor -c job-executor -- sh -c 'echo > /dev/tcp/localhost/2375' && echo "✅ DinD connectivity OK" || echo "❌ DinD connectivity failed"
```

**Check DinD Docker daemon is responding:**
```bash
kubectl -n cicd exec deploy/job-executor -c dind -- docker version
```

**Verify job-executor can use DinD to run containers:**
```bash
# This should show container creation capability
kubectl -n cicd exec deploy/job-executor -c dind -- docker info | grep -i "containers\|running"
```

## 6) Prepare queues

Your executor listens on:
- `cicd.job.queue` (main queue only)

If you need to (re)declare main queue, include TTL argument:

```bash
rabbitmqadmin declare queue name=cicd.job.queue durable=true arguments='{
  "x-message-ttl":300000
}'
```

**Important:** The TTL argument (`x-message-ttl`) must match what the Job Executor expects. If you see queue argument mismatch errors, ensure:
- The queue is declared with `x-message-ttl: 300000` (5 minutes in milliseconds)
- The queue is `durable=true`
- No additional arguments that the executor doesn't expect

**Queue Arguments Mismatch Fix:**
If you encounter errors about queue arguments not matching, delete and recreate the queue:
```bash
# Delete existing queue
rabbitmqadmin delete queue name=cicd.job.queue

# Recreate with correct arguments
rabbitmqadmin declare queue name=cicd.job.queue durable=true arguments='{
  "x-message-ttl":300000
}'
```

## 7) Send a test job

Important: each `script` item is a full shell command. Avoid volume mounts with Mac paths when using DinD.

### 7.1: Simple Echo Job

A basic test job:

```bash
rabbitmqadmin publish routing_key=cicd.job.queue properties='{"content_type":"application/json"}' payload='{
  "jobId":"echo-ok-1",
  "jobName":"Echo",
  "script":["echo hello","echo world"],
  "image":"alpine:3.19",
  "timeout":30,
  "pipelineName":"demo-1",
  "stage":"build-1"
}'
```

Watch executor logs:

```bash
kubectl -n cicd logs deploy/job-executor -f --tail=200
# Expect: Container created and started -> echo output -> exit code 0 -> SUCCESS
```

Inspect running container during a long job (optional):

```bash
rabbitmqadmin publish routing_key=cicd.job.queue properties='{"content_type":"application/json"}' payload='{
  "jobId":"echo-slow-1",
  "jobName":"EchoSlow",
  "script":["echo start","sleep 20","echo end"],
  "image":"alpine:3.19",
  "timeout":60,
  "pipelineName":"demo-2",
  "stage":"build-2"
}'

# Connect to DinD sidecar to inspect containers
kubectl -n cicd exec -it deployment/job-executor -c dind -- sh -lc '
    echo "Recent containers:"; docker ps -a --format "{{.ID}}  {{.Image}}  {{.Status}}  {{.Names}}" | head -n 10;
    id=$(docker ps -q --filter status=running | head -n1);
    echo; echo "Running container logs (tail):"; [ -n "$id" ] && docker logs --tail 50 "$id" || echo "no running container"'
```

### 7.2: Git Clone Job Example

**Important:** Since volume mounts with Mac paths don't work with DinD, use `git clone` inside the job script to fetch source code.

Here's a complete example of a git-clone job:

```bash
rabbitmqadmin publish routing_key=cicd.job.queue properties='{"content_type":"application/json"}' payload='{
  "jobId":"git-clone-build-1",
  "jobName":"Git Clone Build",
  "script":[
    "echo \"Starting git clone build job...\"",
    "rm -rf /workspace/source 2>/dev/null || true",
    "git clone https://github.com/Di-123-Di/Distributed-Ski-Resort-System.git /workspace/source",
    "cd /workspace/source",
    "mvn -B clean install -DskipTests -T 1C",
    "echo \"Git clone build job completed successfully.\""
  ],
  "image":"maven:3.9-eclipse-temurin-17",
  "timeout":600,
  "pipelineName":"git-clone-demo",
  "stage":"build"
}'
```

**Key points for git-clone jobs:**
- Use `rm -rf /workspace/source` to clean before cloning (cloning to `/workspace` itself may fail if mounted)
- Clone to a subdirectory (e.g., `/workspace/source`) instead of directly to `/workspace`
- Change directory (`cd`) after cloning before running build commands
- No volume mounts needed - all source code is fetched via `git clone`

**Watch the job execution:**
```bash
kubectl -n cicd logs deploy/job-executor -c job-executor -f --tail=200
```

**Note:** If your repository requires authentication, see Section 4 (Optional: Git access token) for setting up `GIT_TOKEN`.

## 8) Accessing Job Logs

The system stores job execution logs in MINIO object storage. You can access logs in multiple ways:

### 8.1: Via CLI Report

Reports automatically include log links for each job:

```bash
cicd report --pipeline "My Pipeline" --run 1
# Output includes: logs: http://localhost:9000/cicd-logs/logs/...
```

### 8.2: Via REST API

Get log links for a specific job:

```bash
curl http://localhost:8080/api/pipelines/My-Pipeline/runs/1/stages/build/jobs/compile/logs
# Returns JSON with stdout_url and stderr_url
```

### 8.3: Via MINIO Console

1. Open http://localhost:9001 in your browser
2. Login with `minioadmin` / `minioadmin`
3. Navigate to the `cicd-logs` bucket
4. Browse to `logs/{pipelineName}/{runNo}/{stageName}/{jobName}/`
5. Download or view `stdout.log` and `stderr.log`

### 8.4: Verify Log Storage in Database

Check if logs are stored:

```bash
PGPASSWORD=cicd_password PAGER=cat psql -h localhost -U cicd_user -d cicd_db -c \
  "SELECT job_name, stage_name, status, log_location FROM job_executions \
   WHERE log_location IS NOT NULL ORDER BY created_at DESC LIMIT 10;"
```

**Note:** Logs are stored for both successful and failed jobs, providing complete visibility for debugging.

## 9) Cleanup Tips

### Clean Up Kubernetes Resources

To remove all resources created by this deployment:

```bash
# Delete all resources in the cicd namespace
kubectl delete -f job-executor.yaml
kubectl delete -f config.yaml
kubectl delete -f external-services.yaml
kubectl delete -f namespace.yaml

# Or delete the entire namespace (removes everything)
kubectl delete namespace cicd
```

### Stop Minikube

To stop Minikube completely:

```bash
minikube stop
```

To delete the Minikube cluster (for a fresh start):

```bash
minikube delete
```

### Clean Up Docker Images

If you need to remove the job-executor image from Minikube:

```bash
eval $(minikube docker-env)
docker rmi cicd-job-executor:local
```

Or use Minikube's image management:

```bash
minikube image rm cicd-job-executor:local
```

### Release Ports

If you need to release ports used by services:

```bash
# Release port-forward ports (8082 for Job Executor)
lsof -ti:8082 | xargs kill -9 2>/dev/null || true
```

**Note:** Do not kill ports 5432, 5672, or 15672 if PostgreSQL and RabbitMQ are still needed for other services.

## 10) Notes & Troubleshooting

### Architecture Notes

- **Sidecar Architecture**: DinD runs as a sidecar container in the same Pod as job-executor, sharing the network namespace. This enables `DOCKER_HOST=tcp://localhost:2375` for low-latency communication.
- **External Services**: PostgreSQL and RabbitMQ are exposed via Kubernetes Services (`postgresql-external` and `rabbitmq-external`) that point to your local Mac using Endpoints. This handles dynamic Minikube IP changes.
- **DinD security**: The example exposes TCP 2375 without TLS for local development only. Do not use in production.
- **Volume mounts**: Mac paths (e.g., `/Users/...`) cannot be mounted into containers started by DinD. For local tests, avoid mounts or copy data during the job using `git clone` in the pipeline script. A PVC-based workspace is a future improvement.
- **Probes**: If startup is slow, increase `initialDelaySeconds` in `job-executor.yaml`. Note that probes only apply to the job-executor container, not the DinD sidecar.
- **Resetting state**: Use `kubectl rollout restart deploy/job-executor` to clear in-memory failure flags. Failed pipeline jobs are automatically removed from the queue.
- **Viewing logs**: Use `-c dind` or `-c job-executor` to view logs from a specific container, or omit `-c` to see all containers in the Pod.

### Troubleshooting Connection Issues

**Docker daemon not accessible (DOCKER_HOST issue):**

If you see errors like "Docker is not running" or "error during connect: host is down" when running `docker info`:

1. **Check if DOCKER_HOST is set:**
   ```bash
   echo $DOCKER_HOST
   ```

2. **If DOCKER_HOST points to a remote daemon (e.g., `tcp://192.168.x.x:2376`):**
   This happens when you previously ran `eval $(minikube docker-env)` and the minikube Docker daemon is no longer accessible.

3. **Reset Docker context to use local Docker Desktop:**
   ```bash
   # Unset minikube docker environment
   eval $(minikube docker-env -u)
   
   # Or manually unset the variables
   unset DOCKER_HOST DOCKER_TLS_VERIFY DOCKER_CERT_PATH MINIKUBE_ACTIVE_DOCKERD
   ```

4. **Verify Docker Desktop is accessible:**
   ```bash
   docker info
   # Should show "Operating System: Docker Desktop" not a remote IP
   ```

5. **Note:** The Makefile (`make k8s-up`) automatically sets minikube docker-env when building images, so you don't need to set it manually. Only unset it if you're having connection issues.

**PostgreSQL connection fails:**
1. Verify PostgreSQL is running: `brew services list | grep postgresql`
2. Check if PostgreSQL listens on all interfaces: `grep listen_addresses /opt/homebrew/var/postgresql@*/postgresql.conf`
3. Verify `pg_hba.conf` allows connections (use `host all all 0.0.0.0/0 md5` for testing)
4. Re-run setup script if Minikube IP changed: `./setup-external-services.sh`
5. Test connection directly:
   ```bash
   kubectl -n cicd run psql-test --rm -it --image=postgres:16 --restart=Never \
     --env="PGPASSWORD=cicd_password" -- \
     psql -h postgresql-external -U cicd_user -d cicd_db -c 'SELECT 1'
   ```

**RabbitMQ connection fails:**
1. Verify RabbitMQ is running: `brew services list | grep rabbitmq`
2. Check RabbitMQ config: `cat /opt/homebrew/etc/rabbitmq/rabbitmq.conf | grep listeners`
3. Verify user exists and has permissions: `rabbitmqctl list_users`
4. Re-run setup script if Minikube IP changed: `./setup-external-services.sh`
5. Test connection directly:
   ```bash
   kubectl -n cicd run rabbitmq-test --rm -it --image=nicolaka/netshoot --restart=Never -- \
     nc -zv rabbitmq-external 5672
   ```

**Minikube IP changed:**
If you stopped and restarted Minikube, the host IP may have changed. Simply re-run:
```bash
cd deploy/minikube
./setup-external-services.sh
kubectl -n cicd rollout restart deploy/job-executor  # Restart to pick up new endpoints
```

**Consumer not receiving messages:**
1. Check RabbitMQ connection in job-executor logs: `kubectl -n cicd logs deploy/job-executor -c job-executor | grep -i rabbit`
2. Verify queue exists: `rabbitmqadmin list queues`
3. Verify consumer is listening: Check logs for "Listening on queue: cicd.job.queue"
4. Test message send manually (see section 7)

**Database migrations not running:**
1. Check job-executor logs for Flyway messages: `kubectl -n cicd logs deploy/job-executor -c job-executor | grep -i flyway`
2. Verify database connection:
   ```bash
   kubectl -n cicd run psql-test --rm -it --image=postgres:16 --restart=Never \
     --env="PGPASSWORD=cicd_password" -- \
     psql -h postgresql-external -U cicd_user -d cicd_db -c 'SELECT 1'
   ```
3. Test database write manually:
   ```bash
   kubectl -n cicd run psql-write-test --rm -it --image=postgres:16 --restart=Never \
     --env="PGPASSWORD=cicd_password" -- \
     psql -h postgresql-external -U cicd_user -d cicd_db -c \
     "CREATE TABLE IF NOT EXISTS test_table (id SERIAL PRIMARY KEY, data TEXT); \
      INSERT INTO test_table (data) VALUES ('test'); SELECT * FROM test_table;"
   ```
4. Check if schema history exists: `psql -h localhost -U cicd_user -d cicd_db -c "SELECT * FROM flyway_schema_history;"`

**Image pull failures (ImagePullBackOff):**
If you see `ImagePullBackOff` or `ErrImagePull` errors:

1. **Verify image exists in Minikube's Docker daemon:**
   ```bash
   eval $(minikube docker-env)
   docker images | grep cicd-job-executor
   ```

2. **Check pod events for details:**
   ```bash
   kubectl -n cicd describe pod -l app=job-executor | grep -A 10 "Events:"
   ```

3. **Common causes and fixes:**
   - **Image not built:** Rebuild the image using Section 2 instructions
   - **Wrong image name:** Verify `image: cicd-job-executor:local` in `job-executor.yaml` matches what you built
   - **ImagePullPolicy mismatch:** The deployment uses `imagePullPolicy: IfNotPresent`, which should work for local images. If it still fails, ensure the image is actually in Minikube's Docker daemon
   - **Minikube context lost:** Re-run `eval $(minikube docker-env)` and rebuild the image

4. **Force image pull (if needed):**
   ```bash
   # Rebuild and ensure it's loaded
   eval $(minikube docker-env)
   docker build -t cicd-job-executor:local cicd-job-executor-service
   
   # Restart the deployment to pick up the image
   kubectl -n cicd rollout restart deploy/job-executor
   ```

**Job container image pull failures:**
If job containers fail to pull their images (e.g., `maven:3.9-eclipse-temurin-17`):

1. **Check if DinD can access Docker Hub:**
   ```bash
   kubectl -n cicd exec deploy/job-executor -c dind -- docker pull alpine:3.19
   ```

2. **Test network connectivity from DinD:**
   ```bash
   kubectl -n cicd exec deploy/job-executor -c dind -- wget -qO- https://registry-1.docker.io/v2/ || echo "Network connectivity issue"
   ```

3. **Common causes:**
   - **Network issues:** Check Minikube's network configuration
   - **Firewall blocking:** Ensure Docker Hub access is not blocked
   - **DNS issues:** Verify DNS resolution from within the DinD container
