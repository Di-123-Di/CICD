# Week 6

## Completed tasks

| Task | Weight | Assigned |
|------|--------|----------|
| [[K8s] Deploy DinD on Minikube (docker:dind)](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | S | @linmengl28 |
| [[K8s] Deploy Job Executor on Minikube with DOCKER_HOST](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | M | @linmengl28 |
| [[Infra] Configure RabbitMQ and Postgres connectivity for K8s](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | S | @Di-123-Di |
| [[Smoke Test] End-to-end execution via RabbitMQ on Minikube (git clone)](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | S | @Di-123-Di |
| [[Config] Kubernetes Secrets and ConfigMaps for credentials and env](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | S | @Di-123-Di |
| [[Docs] Minikube runbook (DinD + local DB/RMQ, git clone pattern)](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | S | @linmengl28 |
| [[Tooling] Local K8s scripts (build, load, apply, smoke with git clone)](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | S | @Di-123-Di |
| [[Docs/Reports] Week 6 Weekly Report](https://github.com/CS7580-SEA-2025/tb-cicd/issues/TBD) | S | @linmengl28 |

## Carry over tasks

*No carry over tasks for Week 6*

## What worked this week?

1. **Issue Resolution Process Standardization** – Established a comprehensive issue completion workflow that includes checking all unit tests, ensuring integration tests pass, verifying build packages succeed, and running end-to-end pipeline execution. This standardized process improved code quality and catch issues earlier in the development cycle.

2. **Kubernetes Minikube Deployment** – Successfully deployed the CI/CD system to Minikube using DinD sidecar architecture. Both job-executor and DinD run in the same Pod, using `DOCKER_HOST=tcp://localhost:2375` for low-latency communication. This sidecar approach simplifies configuration and eliminates Service discovery complexity.

3. **Minikube Runbook Documentation** – Created comprehensive runbook at `deploy/minikube/README.md` and `deploy/minikube/Test-Guide.md` covering Minikube setup, image build/load, manifest deployment, local PostgreSQL/RabbitMQ configuration, DinD connectivity checks, git-clone job patterns, DLQ troubleshooting, and cleanup procedures.

## What did not work this week?

1. **K8s Configuration Complexity with Local Services** – Configuring K8s deployments to connect to local RabbitMQ and PostgreSQL services required significant effort, especially when dealing with local file configurations (e.g., `postgresql.conf`, `pg_hba.conf`, `rabbitmq.conf`). The need to allow Minikube network ranges in PostgreSQL's `pg_hba.conf` and ensure services listen on `0.0.0.0` added unexpected complexity.

2. **Volume Mount Limitations in K8s** – The previous Docker Compose approach used host volume mounts (e.g., `/Users/...`) to access local code, which doesn't work well in K8s environments. Mac paths cannot be mounted into containers started by DinD, requiring alternative approaches like git remote clone for code access. This architectural change impacts how jobs access source code.

3. **DinD Architecture Decision** – Initially considered separating job-executor and DinD into different Pods with Service communication, but this required more complex configuration and network setup. The final sidecar approach (same Pod) was simpler but required careful consideration of Pod lifecycle and resource allocation.