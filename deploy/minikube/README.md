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
- `config.yaml` points DB and RabbitMQ to your Mac via `host.minikube.internal`

## 4) Configure local PostgreSQL (on your Mac)

Ensure PostgreSQL listens on all interfaces and allows Minikube networks.

Edit `postgresql.conf` (path varies, examples):
- `/opt/homebrew/var/postgres/postgresql.conf` or `/opt/homebrew/var/postgresql@16/postgresql.conf`

Set:

```
listen_addresses = '*'
```

Edit `pg_hba.conf` (same directory) and allow Minikube ranges.

**Note**: These are Minikube cluster network ranges (not your personal IP):
- `10.244.0.0/16` - Kubernetes Pod CIDR (default, where pods get IPs)
- `192.168.105.0/24` - Minikube node network (may vary by driver/setup)

To check your actual Minikube network ranges:

```bash
# Check Pod CIDR
kubectl cluster-info dump | grep -i cidr

# Check node IP range
minikube ip
# Example output: 192.168.105.2 -> use 192.168.105.0/24
```

Add these lines to `pg_hba.conf`:

```
host all all 10.244.0.0/16 md5
host all all 192.168.105.0/24 md5
```

If your Minikube uses different ranges, adjust accordingly.

Restart Postgres:

```bash
brew services restart postgresql@16   # or your installed version
```

Connectivity test from Minikube:

```bash
kubectl -n cicd run psql-check --rm -it --image=postgres:16 --restart=Never --env PGPASSWORD=cicd_password -- \
  psql -h host.minikube.internal -U cicd_user -d cicd_db -c 'select 1'
```

`config.yaml` sets (adjust if needed):
- `SPRING_DATASOURCE_URL=jdbc:postgresql://host.minikube.internal:5432/cicd_db?options=-c%20timezone%3DUTC`
- `SPRING_DATASOURCE_USERNAME=cicd_user`
- `SPRING_DATASOURCE_PASSWORD=cicd_password`

## 5) Configure local RabbitMQ (on your Mac)

RabbitMQ must listen on `0.0.0.0:5672` and allow your user.

Edit `/opt/homebrew/etc/rabbitmq/rabbitmq.conf`:

```
listeners.tcp.default = 0.0.0.0:5672
loopback_users.guest = false
# optional UI
management.tcp.port = 15672
```

Restart:

```bash
brew services restart rabbitmq
```

Ensure user/permissions (example user: `admin`/`admin`, vhost `/`):

```bash
rabbitmqctl add_user admin admin || true
rabbitmqctl set_user_tags admin administrator
rabbitmqctl set_permissions -p / admin ".*" ".*" ".*"
```

Connectivity test from Minikube:

```bash
kubectl -n cicd run netcheck --rm -it --image=nicolaka/netshoot --restart=Never -- \
  bash -lc "nc -vz host.minikube.internal 5672 || true"
```

`config.yaml` sets:
- `RABBITMQ_HOST=host.minikube.internal`
- `RABBITMQ_PORT=5672`
- `RABBITMQ_USERNAME=admin`
- `RABBITMQ_PASSWORD=admin`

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

## 6) Verify DinD and Job Executor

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

Job Executor health:

```bash
kubectl -n cicd port-forward svc/job-executor 8082:8082 &
curl -f http://localhost:8082/job-executor/api/jobs/health || true
```

## 7) Prepare queues and DLQ

Your executor listens on:
- `cicd.job.queue` (main)
- `cicd.job.dlq` (dead-letter)
- `job.retry.exhausted.dlq` (retry DLQ)

If you need to (re)declare main queue, include existing args (example TTL + DLX):

```bash
rabbitmqadmin declare queue name=cicd.job.queue durable=true arguments='{
  "x-message-ttl":300000,
  "x-dead-letter-exchange":"cicd.job.exchange",
  "x-dead-letter-routing-key":"cicd.job.dlq"
}'
```

Purge DLQs during local testing:

```bash
rabbitmqadmin purge queue name=cicd.job.dlq
rabbitmqadmin purge queue name=job.retry.exhausted.dlq
```

## 8) Send a test job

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

## 9) Notes & Troubleshooting

- **Sidecar Architecture**: DinD runs as a sidecar container in the same Pod as job-executor, sharing the network namespace. This enables `DOCKER_HOST=tcp://localhost:2375` for low-latency communication.
- **DB/RabbitMQ local**: Pods access your Mac via `host.minikube.internal`. Ensure services listen on `0.0.0.0` and pg_hba permits Minikube ranges.
- **DinD security**: The example exposes TCP 2375 without TLS for local development only. Do not use in production.
- **Volume mounts**: Mac paths (e.g., `/Users/...`) cannot be mounted into containers started by DinD. For local tests, avoid mounts or copy data during the job. A PVC-based workspace is a future improvement.
- **Probes**: If startup is slow, increase `initialDelaySeconds` in `job-executor.yaml`. Note that probes only apply to the job-executor container, not the DinD sidecar.
- **Resetting state**: Purge DLQs and `kubectl rollout restart deploy/job-executor` to clear in-memory failure flags.
- **Viewing logs**: Use `-c dind` or `-c job-executor` to view logs from a specific container, or omit `-c` to see all containers in the Pod.
