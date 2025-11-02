# Minikube Deployment (DinD Sidecar + Job Executor)

This guide deploys the Job Executor into Minikube with:
- Docker-in-Docker (DinD) as a sidecar container in the same Pod (for running job containers)
- Local PostgreSQL and local RabbitMQ via `host.minikube.internal`

**Note**: DinD runs as a sidecar alongside job-executor in the same Pod, using `DOCKER_HOST=tcp://localhost:2375` for low-latency communication.

## Prerequisites

- Minikube installed and running. If not installed, follow this [Minikube Installation Guide](https://devopscube.com/minikube-mac/).
- kubectl configured
- Docker (for building images)
- PostgreSQL and RabbitMQ running locally on your Mac

## 1) Start Minikube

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

Create namespace:

```bash
kubectl create namespace cicd || true
```

## 2) Build/Load the Job Executor image

Option A: Build directly into Minikube’s Docker daemon

```bash
eval $(minikube docker-env)
docker build -t cicd-job-executor:local /Users/amy/7580/tb-cicd/cicd-job-executor-service
```

Option B: Build locally, then load into Minikube

```bash
docker build -t cicd-job-executor:local /Users/amy/7580/tb-cicd/cicd-job-executor-service
minikube image load cicd-job-executor:local
```

## 3) Apply Kubernetes manifests

```bash
kubectl apply -f namespace.yaml
kubectl apply -f config.yaml
kubectl apply -f job-executor.yaml

kubectl -n cicd rollout status deploy/job-executor
```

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

### 5.4: Verify RabbitMQ Consumer Connection

Check if the job-executor successfully connects to RabbitMQ by examining logs:

```bash
kubectl -n cicd logs deploy/job-executor -c job-executor | grep -i rabbitmq
```

Look for messages like:
- "Connected to RabbitMQ"
- "Listening on queue: cicd.job.queue"
- No connection errors

## 6) Prepare queues

Your executor listens on:
- `cicd.job.queue` (main queue only)

If you need to (re)declare main queue, include TTL argument:

```bash
rabbitmqadmin declare queue name=cicd.job.queue durable=true arguments='{
  "x-message-ttl":300000
}'
```

Note: Dead letter queues have been removed. When a pipeline fails, all remaining jobs from that pipeline are automatically removed from the queue.

## 7) Send a test job

Important: each `script` item is a full shell command. Avoid volume mounts with Mac paths when using DinD.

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

## 8) Notes & Troubleshooting

### Architecture Notes

- **Sidecar Architecture**: DinD runs as a sidecar container in the same Pod as job-executor, sharing the network namespace. This enables `DOCKER_HOST=tcp://localhost:2375` for low-latency communication.
- **External Services**: PostgreSQL and RabbitMQ are exposed via Kubernetes Services (`postgresql-external` and `rabbitmq-external`) that point to your local Mac using Endpoints. This handles dynamic Minikube IP changes.
- **DinD security**: The example exposes TCP 2375 without TLS for local development only. Do not use in production.
- **Volume mounts**: Mac paths (e.g., `/Users/...`) cannot be mounted into containers started by DinD. For local tests, avoid mounts or copy data during the job using `git clone` in the pipeline script. A PVC-based workspace is a future improvement.
- **Probes**: If startup is slow, increase `initialDelaySeconds` in `job-executor.yaml`. Note that probes only apply to the job-executor container, not the DinD sidecar.
- **Resetting state**: Use `kubectl rollout restart deploy/job-executor` to clear in-memory failure flags. Failed pipeline jobs are automatically removed from the queue.
- **Viewing logs**: Use `-c dind` or `-c job-executor` to view logs from a specific container, or omit `-c` to see all containers in the Pod.

### Troubleshooting Connection Issues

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
