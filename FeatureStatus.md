# Feature Status

This document provides a comprehensive overview of implemented and partially implemented features in the CI/CD Pipeline System.

---

## Fully Implemented Features

### Pipeline Configuration

- YAML v1.2 format with Jackson parser
- Configuration files stored in `.pipelines/` folder at repository root
- Supported configuration keys:
  - `pipeline.name` - unique pipeline identifier
  - `pipeline.description` - optional description
  - `stages` - list of stage names (defaults to `[build, test, docs]`)
  - `<job>.stage` - stage assignment
  - `<job>.needs` - job dependencies within same stage
  - `<job>.image` - Docker image for execution
  - `<job>.script` - commands (string or list)
  - `<job>.artifacts` - artifact patterns for upload

### Pipeline Validation

- At least 1 stage must be defined
- Stage names must be unique (no duplicates)
- No empty stages allowed
- Job names must be unique (no duplicates)
- `needs` must reference jobs in the same stage
- Circular dependency detection with cycle path reporting
- Error format: `filename:line:column: message`
- Type mismatch errors report the key, given value, and expected type

---

### CLI Commands

**Common Options (all commands):**
- `--help`, `-h` - display help information
- `--version` - display version information
- `-v`, `--verbose` - enable verbose output
- `--no-color` - disable colored output

#### `verify` - Pipeline Validation

- Accepts file path or directory path as input
- Validates single file or all YAML files in directory
- Reports validation errors with filename, line, column, and message
- Circular dependencies report the job names creating the cycle

#### `dryrun` - Execution Planning

- Validates configuration file first
- Outputs execution order showing stages and jobs
- Shows image and script for each job
- Output is valid YAML format

#### `run` - Pipeline Execution (Asynchronous)

- `--name <string>` - run pipeline by name from `.pipelines/`
- `--file <filepath>` - run pipeline from specific file (can run from any directory)
- `--branch <string>` - Git branch validation (default: `main`)
- `--commit <string>` - Git commit validation (supports short hash)
- Blocks execution if uncommitted changes detected
- Blocks execution if current branch/commit doesn't match specified values
- Automatically detects Git repository from pipeline file's location

**Asynchronous Behavior:**
- Returns immediately without waiting for pipeline completion
- On success: outputs `<PipelineName> run: <runNumber>`
- On request error: reports validation error and exits with error code
- On internal error: reports error and suggests creating an issue

#### `status` - Execution Status Query

- `cicd status --repo <url>` - status of all runs for a repository
- `cicd status <pipeline>` - status of runs for a pipeline (by name)
- `cicd status <filepath>` - status of runs for a pipeline (by file path)
- `cicd status <pipeline> --run <n>` - status of specific run
- Automatically detects Git repository from pipeline file's location

**Status Values:**
- `Pending` - waiting for execution (stage: all jobs pending)
- `Running` - currently executing (stage: at least one job running)
- `Success` - completed successfully (stage: all jobs succeeded)
- `Failed` - completed unsuccessfully (stage: at least one job failed)
- `Skipped` - not executed due to previous job/stage failure

#### `report` - Multi-level Reporting

- `cicd report --pipeline <name>` - all runs for a pipeline
- `cicd report --pipeline <name> --run <n>` - specific run
- `cicd report --pipeline <name> --run <n> --stage <s>` - specific stage
- `cicd report --pipeline <name> --run <n> --stage <s> --job <j>` - specific job

**Recorded Information:**

Per Pipeline Run:
- `run-no` - incrementing run number
- `status` - success or failed
- `git-repo` - repository URL
- `git-branch` - branch name
- `git-hash` - commit hash
- `start` / `end` - timestamps

Per Stage and Job:
- `name` - stage/job name
- `status` - execution status
- `start` / `end` - timestamps
- `logs` - URL to download logs (jobs only)
- `artifacts` - artifact locations (jobs only)

---

### Artifacts

- Specified via `artifacts` key in job configuration
- Uploaded after job completes successfully
- Stored in MINIO object storage

**Supported Patterns:**
- Single file: `README.md`
- Directory (recursive): `build/`
- Star wildcard: `*.jar`, `READ*`, `build/reports/*.html`
- Single-level wildcard: `build/*/doc/`
- Double-star recursive: `build/**/distribution/`, `**/*.class`

**Artifact Reporting:**
- Reports include artifact locations for download

---

### Logs

- Collects stdout and stderr from all job executions
- Stored in MINIO persistent storage
- Available for both successful and failed jobs
- Skipped jobs do not have logs (not executed)
- Direct URL access for download
- Reports include log links for each job

---

### Message Queue (RabbitMQ)

- Asynchronous communication between Pipeline Service and Job Executor Service
- Pipeline Service publishes jobs to RabbitMQ queue
- Job Executor Service consumes jobs from queue
- Concurrent message consumption (6-10 configurable consumers)
- Enables parallel job execution within a stage (jobs without dependencies run concurrently)
- Message TTL (5-minute expiration) for unprocessed messages
- Automatic job status updates back to database

---

### Database Persistence (PostgreSQL)

- Pipeline execution records (pipeline name, status, run number, timestamps)
- Stage execution records (stage name, status, timestamps)
- Job execution records (job name, status, timestamps, log locations, artifact URLs)
- Git metadata (repository URL, branch, commit hash)
- Flyway migrations for schema management

---

### Kubernetes Deployment

**Stateless Components (K8s Enabled):**
- Pipeline Service - deployed in k8s cluster
- Job Executor Service - deployed in k8s with DinD sidecar

**Stateful Components (External):**
- PostgreSQL - runs on host, exposed via k8s Endpoints
- RabbitMQ - runs on host, exposed via k8s Endpoints
- MINIO - runs on host, accessible from k8s pods

**Deployment Options:**
- Minikube with Docker-in-Docker (DinD) sidecar architecture
- Pre-built Docker Hub images available
- Setup scripts for external service configuration

---

### Microservices

**Pipeline Service (Port 8080):**
- Job orchestration and workflow management
- REST API for execution, status, and reporting
- RabbitMQ integration for async job publishing
- PostgreSQL persistence

**Job Executor Service (Port 8082):**
- Docker container-based job execution
- Concurrent job processing (6-10 RabbitMQ consumers)
- Automatic failure handling (skip subsequent jobs on failure)
- Log and artifact collection

> See [API_DOCUMENTATION.md](API_DOCUMENTATION.md) for detailed API reference.

---

### Project CI/CD Pipelines (GitHub Actions)

**PR Validation Pipeline** (triggered on pull requests):
- Code Quality Checks: SpotBugs static analysis, compilation
- Integration Tests: Checkstyle code style validation, unit tests, integration tests, JaCoCo code coverage
- BATS Tests: CLI end-to-end shell script tests
- Security Scan: SpotBugs security vulnerability analysis

**Main Branch Validation** (triggered on push to main):
- Compile and package all modules
- Run unit tests
- Upload build artifacts

**CLI Release** (triggered on version tags like v1.0.0):
- Build CLI JAR with dependencies
- Create release archives (.tar.gz, .zip)
- Auto-generate changelog from git commits
- Create GitHub release with downloadable files

**Docker Publish** (triggered on releases):
- Build Pipeline Service and Job Executor Service JARs
- Build multi-platform Docker images (linux/amd64, linux/arm64)
- Push images to Docker Hub

**Release Pipeline** (triggered on version tags):
- Full validation with all tests
- Code coverage threshold verification
- Build and upload release artifacts


---

## Partially Implemented Features

### Code Coverage

- CLI module has 60% branch coverage threshold, other modules have 70%
- These thresholds were discussed with the professor and meet production-level requirements

### Horizontal Pod Scaling

- Currently runs 1 pod per service (Pipeline Service: 1 pod, Job Executor: 1 pod with DinD sidecar)
- Parallelism achieved via multiple RabbitMQ consumers (6-10) within single pod
- Future: support multiple Job Executor pods for higher throughput

### Concurrent Pipeline Execution

- Multiple pipelines can run simultaneously, but performance depends on machine resources
- Running many pipelines concurrently may cause slowdowns on resource-constrained machines
- DinD sidecar has resource limits (CPU: 2 cores, Memory: 4GB by default)

### Port Forwarding Stability

- `kubectl port-forward` may disconnect after extended idle periods
- This is a Kubernetes/kubectl limitation, not a project issue
- Workaround: re-run port-forward command when disconnected


### Build Performance

- Full build with integration tests (`mvn clean install`) takes 15+ minutes
- Use `mvn clean install -DskipTests` for faster development builds

### RabbitMQ Dead Letter Queue

- No dead letter queue configured for failed messages
- When a job fails, the pipeline is marked as failed and all remaining jobs from that pipeline are removed from queue without execution

### Virtual Machine Deployment Performance

- Kubernetes deployment on virtual machines takes significantly longer than on physical machines (15-20 minutes vs 2-3 minutes)
- First-time deployment is slower due to Docker image downloads from Docker Hub
- Performance is affected by VM resource constraints (CPU, memory, disk I/O) and nested virtualization overhead
- Subsequent deployments are faster once images are cached

### Docker Image Architecture Support

- Docker Hub images currently support only **amd64/x86_64** and **arm64/aarch64** architectures
- Other architectures (arm/v7, s390x, ppc64le, riscv64) are not supported
- Releases automatically build and push multi-architecture images for both amd64 and arm64
- For unsupported architectures, users must build images locally using Option 2 (local build)

