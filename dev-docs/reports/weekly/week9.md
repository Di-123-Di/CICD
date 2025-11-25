# Week 9

## Completed tasks

| Task | Weight | Assigned |
|------|--------|----------|
| [[Artifacts] Parse and validate artifact specifications in YAML configuration](https://github.com/CS7580-SEA-2025/tb-cicd/issues/115) | M | @Di-123-Di |
| [[Artifacts] Implement artifact collection and upload functionality](https://github.com/CS7580-SEA-2025/tb-cicd/issues/116) | M | @Di-123-Di |
| [[Artifacts] Enable downstream jobs to download and use artifacts from previous jobs](https://github.com/CS7580-SEA-2025/tb-cicd/issues/117) | M | @Di-123-Di |
| [[Artifacts] Include artifact information in report sub-command output](https://github.com/CS7580-SEA-2025/tb-cicd/issues/118) | M | @Di-123-Di |
| [[K8s] Create Kubernetes deployment manifests and deploy pipeline service](https://github.com/CS7580-SEA-2025/tb-cicd/issues/119) | M | @linmengl28 |
| [[K8s] Integration and end-to-end testing for pipeline service in Kubernetes](https://github.com/CS7580-SEA-2025/tb-cicd/issues/120) | M | @linmengl28 |
| [[K8s] Load testing, deployment automation, and documentation for pipeline service](https://github.com/CS7580-SEA-2025/tb-cicd/issues/121) | S | @linmengl28 |
| [[Quality] Code quality checks and validation](https://github.com/CS7580-SEA-2025/tb-cicd/issues/122) | M | @linmengl28 @Di-123-Di |
| [[Documentation] Create weekly report](https://github.com/CS7580-SEA-2025/tb-cicd/issues/123) | S | @linmengl28 |

## Carry over tasks

*No carry over tasks for Week 9*

## What worked this week?

1. **Complete Artifacts Feature Implementation** – Successfully implemented the full artifacts feature set, including YAML parsing and validation, artifact collection and upload to MINIO, artifact download for downstream jobs, and artifact information display in report commands. The system now supports comprehensive artifact management with pattern matching (single files, directories, `*` patterns, and `**` recursive patterns), enabling users to easily share build outputs and test results between pipeline jobs.

2. **Kubernetes Deployment of Pipeline Service** – Successfully deployed the Pipeline Service to Kubernetes with proper configuration for external service connectivity (PostgreSQL and RabbitMQ). Created comprehensive Kubernetes manifests including Deployment, Service, ConfigMap, and Secrets, with proper health checks and resource limits. The service correctly integrates with the existing Job Executor Service in Kubernetes and maintains connectivity to external services running locally.

## What did not work this week?

1. **Minikube Image Build Performance** – Building Docker images directly in Minikube takes a long time (3-5 minutes), especially on the first build when base images need to be downloaded. This remains a significant bottleneck for development workflow, especially for users who need to frequently rebuild images during development. Future optimization could include using image caching strategies or pre-built base images, but we need to resolve the connectivity issues first before revisiting Docker Hub or other image registry solutions.

2. **Docker Hub Image Connectivity Issues** – To solve the problem above, we implemented Docker Hub integration to speed up image builds by pulling pre-built images instead of building locally. However, we encountered significant connectivity issues between the Pipeline Service and Job Executor Service when using Docker Hub images. The services could pull images successfully, but there were intermittent connection problems and service discovery issues in the Kubernetes environment. Due to these reliability problems, we temporarily abandoned the Docker Hub approach and reverted to local image builds.