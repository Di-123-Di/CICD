# CI/CD Pipeline Management System

## System Overview

This document presents the system architecture of the CI/CD Pipeline Management System. The system follows a distributed architecture with local CLI handling user interactions, a centralized Spring Boot service for pipeline management, and Kubernetes-based job execution for scalable processing.

## System Architecture

The system provides a distributed architecture that separates concerns between local user interaction, centralized pipeline management, and scalable job execution. This design enables better scalability, maintainability, and operational flexibility.

### System Architecture Diagram

```mermaid
graph TB
    %% Users
    User[👤 User]
    
    %% Local CLI
    subgraph LocalEnv["💻 Local Environment"]
        CLI[CLI Tool<br/>Java 21 + Picocli<br/>Local Pipeline Validation<br/>User Input Handling]
    end
    
    %% Kubernetes Cluster
    subgraph K8sCluster["☸️ Kubernetes Cluster (Minikube)"]
        subgraph PS_Pod["Pipeline Service Pod"]
            PipelineService[Pipeline Service<br/>Spring Boot 3.2.5<br/>Docker Hub Image<br/>HTTP API<br/>Pipeline Management<br/>Job Orchestration]
        end
        subgraph JE_Pod["Job Executor Pod"]
            JE_Container[Job Executor Service<br/>Spring Boot 3.2.5<br/>Docker Hub Image<br/>Concurrent Consumers]
            DinD[DinD Sidecar<br/>Docker-in-Docker<br/>Container Runtime]
            JobContainers[Job Containers<br/>Parallel Execution]
        end
        JE_Container -->|DOCKER_HOST| DinD
        DinD -->|Create & Run| JobContainers
    end
    
    %% External Services
    subgraph ExternalServices["🌐 External Services"]
        RabbitMQ[RabbitMQ<br/>Message Queue<br/>Job Processing<br/>External Service]
        PostgreSQL[(PostgreSQL 15+<br/>Primary Database<br/>External Service)]
        MinIO[MinIO<br/>Object Storage<br/>Logs & Artifacts<br/>External Service]
    end
    
    %% User to CLI (Bidirectional)
    User <-->|"Commands & Responses"| CLI
    
    %% CLI to Pipeline Service (HTTP)
    CLI -->|"HTTP Requests<br/>Pipeline Validation<br/>Job Submission"| PipelineService
    PipelineService -->|"HTTP Responses<br/>Validation Results<br/>Job Status"| CLI
    
    %% Pipeline Service to Database (Bidirectional)
    PipelineService <-->|"Store & Query Data"| PostgreSQL
    
    %% Pipeline Service to RabbitMQ (Bidirectional)
    PipelineService <-->|"Publish Jobs"| RabbitMQ
    
    %% Job Executor to RabbitMQ (Bidirectional)
    JE_Container <-->|"Pull Jobs from Queue<br/>(Concurrent Consumers)"| RabbitMQ
    
    %% Job Executor to Database (Bidirectional)
    JE_Container <-->|"Store Job Results<br/>& Status Updates"| PostgreSQL
    
    %% Job Executor to MinIO (Bidirectional)
    JE_Container <-->|"Upload Logs & Artifacts<br/>Download Artifacts"| MinIO
    
    %% Styling
    classDef userClass fill:#e1f5fe,stroke:#01579b,stroke-width:3px
    classDef localClass fill:#e8f5e8,stroke:#1b5e20,stroke-width:2px
    classDef centralClass fill:#fff3e0,stroke:#e65100,stroke-width:2px
    classDef k8sPodClass fill:#e3f2fd,stroke:#0277bd,stroke-width:2px
    classDef k8sDinDClass fill:#fff3e0,stroke:#e65100,stroke-width:2px
    classDef k8sJobClass fill:#f3e5f5,stroke:#7b1fa2,stroke-width:2px
    classDef dbClass fill:#fce4ec,stroke:#880e4f,stroke-width:2px
    classDef queueClass fill:#fff8e1,stroke:#f57c00,stroke-width:2px
    class User userClass
    class CLI localClass
    class PipelineService k8sPodClass
    class JE_Container k8sPodClass
    class DinD k8sDinDClass
    class JobContainers k8sJobClass
    class PostgreSQL dbClass
    class RabbitMQ queueClass
    class MinIO queueClass
```

### System Components

#### **Distributed Architecture**
- **Local CLI**: Handles user input and local pipeline validation
- **Pipeline Service (Kubernetes)**: HTTP API for pipeline management and job orchestration
  - **Deployment**: Kubernetes Pod using Docker Hub image (`linmengl28/cicd-pipeline-service:latest`)
- **Job Executor Service (Kubernetes)**: Scalable job processing using K8s Pod with DinD sidecar
  - **Deployment**: Kubernetes Pod with Job Executor Service + DinD sidecar
  - **Image Source**: Docker Hub (`linmengl28/cicd-job-executor-service:latest`)
  - **Concurrent Processing**: Job Executor configured with concurrent consumers (6-10 threads) for parallel job execution
- **HTTP Communication**: RESTful API between CLI and Pipeline Service (K8s Pod)
- **Asynchronous Job Processing**: RabbitMQ (external service) for job queuing and distribution
- **PostgreSQL Database**: External database for data persistence (local or managed service)
- **MinIO Object Storage**: External object storage for job logs and artifacts (optional, runs outside K8s)
- **Scalable Execution**: Both Pipeline Service and Job Executor run in Kubernetes cluster with Docker-in-Docker for job isolation

### Communication Patterns

#### **Asynchronous Request Flow**
1. **User** → **CLI** (local user input and pipeline validation)
2. **CLI** → **Pipeline Service** (HTTP request for pipeline management)
3. **Pipeline Service** → **PostgreSQL Database** (store pipeline execution)
4. **Pipeline Service** → **RabbitMQ** (publish job to queue)
5. **Pipeline Service** → **CLI** (HTTP response with execution ID and run number)
6. **CLI** → **User** (immediately return with run number, execution continues asynchronously)
7. **Job Executor (K8s Pod)** → **RabbitMQ** (consume jobs from queue with configured concurrent consumers)
8. **Job Executor** → **DinD Sidecar** (create job container via `DOCKER_HOST=tcp://localhost:2375`)
9. **DinD Sidecar** → **Job Container** (execute job in isolated container)
10. **Job Executor** → **PostgreSQL Database** (store job results, logs, and status updates)
11. **User** → **CLI** (optional: query status using `cicd status` command)
12. **CLI** → **Pipeline Service** (HTTP GET request for execution status)
13. **Pipeline Service** → **PostgreSQL Database** (query execution status)
14. **Pipeline Service** → **CLI** (return current execution status)
15. **CLI** → **User** (display execution status and results)

#### **Key Architecture Features**
- **Distributed Components**: CLI (local), Pipeline Service (K8s Pod), and Job Executor (K8s Pod)
- **HTTP API**: RESTful communication between CLI and Pipeline Service (K8s Pod)
- **Local Validation**: CLI handles initial pipeline validation locally
- **Centralized Management**: Pipeline Service (K8s Pod) manages pipeline lifecycle
- **Kubernetes Deployment**: Both Pipeline Service and Job Executor deployed as K8s Deployments using Docker Hub images
- **External Services**: RabbitMQ, PostgreSQL, and MinIO run outside Kubernetes cluster
- **DinD Sidecar Pattern**: Job Executor uses Docker-in-Docker sidecar for container execution
- **Concurrent Processing**: Job Executor configured with concurrent consumers (6-10 threads) enables parallel job execution
- **Scalable Execution**: Kubernetes for resource management and scaling
- **Asynchronous Execution**: Pipeline execution starts immediately and continues in background
- **Immediate Return**: CLI returns run number immediately after job submission
- **Status Query**: Users can query execution status on-demand using `cicd status` command
- **User Experience**: Real-time progress indicators and final results display
- **No Build Required**: Users deploy using pre-built Docker Hub images

### Kubernetes Deployment Architecture

#### **Kubernetes Deployment Model**
- **Pipeline Service**: Deployed as Kubernetes Deployment Pod using Docker Hub image (`linmengl28/cicd-pipeline-service:latest`)
- **Job Executor Service**: Deployed as Kubernetes Deployment Pod using Docker Hub image (`linmengl28/cicd-job-executor-service:latest`) with DinD sidecar
- **External Services**: PostgreSQL, RabbitMQ, and MinIO run outside Kubernetes cluster (external services)

**In Our Architecture:**
- **Pipeline Service Pod**: Single pod running Pipeline Service container
- **Job Executor Pod**: Single pod with two containers (Job Executor + DinD sidecar)
- **Concurrent Consumers**: Job Executor configured with 6-10 concurrent consumers (threads) for parallel processing
- **DinD Sidecar**: Provides Docker daemon for creating and managing job containers
- **External Service Access**: PostgreSQL, RabbitMQ, and MinIO accessed from K8s pods via external endpoints (host network or service endpoints)

### MinIO Object Storage Integration

#### **MinIO Connection and Usage**
MinIO is an external object storage service used for persistent storage of job logs and artifacts:

**Deployment:**
- **Location**: Runs outside Kubernetes cluster (on host machine)
- **Access**: Accessed from K8s pods via `host.minikube.internal:9000` (Minikube host network)
- **Public Endpoint**: `http://localhost:9000` (for browser access)

**Connection Configuration:**
- **Endpoint**: Configured via `MINIO_ENDPOINT` environment variable (default: `http://localhost:9000`)
- **Public Endpoint**: Configured via `MINIO_PUBLIC_ENDPOINT` (for generating public URLs)
- **Access Key**: Configured via `MINIO_ACCESS_KEY` (default: `minioadmin`)
- **Secret Key**: Configured via `MINIO_SECRET_KEY` (default: `minioadmin`)
- **Bucket**: Configured via `MINIO_BUCKET` (default: `cicd-logs`)

**Usage:**
- **Log Storage**: Job Executor uploads job execution logs (stdout/stderr) to MinIO
- **Artifact Storage**: Job Executor collects artifacts from job containers and uploads to MinIO
- **Artifact Download**: Job Executor downloads artifacts from MinIO for jobs with dependencies
- **Optional Service**: MinIO is optional - if not available, log/artifact uploads are skipped

**Log Collection and Upload Flow:**
1. **Job Container Execution**: Job Executor uses Docker API (`execCreateCmd` + `execStartCmd`) to execute script in container
2. **Log Capture**: Job Executor captures stdout/stderr streams in real-time via `ResultCallback` (not copying files)
3. **Log Storage**: Logs are stored in Job Executor's memory (StringBuilder) during execution
4. **Log Upload**: Job Executor uploads captured logs to MinIO using MinioClient
5. **Why Job Executor Captures and Uploads**: 
   - Logs are execution output streams, not files in container
   - Job Executor captures streams directly during execution
   - Job Executor has MinIO client access and network connectivity

**Artifact Collection and Upload Flow:**
1. **Job Container Execution**: Job runs in DinD container and produces artifacts (files)
2. **Artifact Collection**: Job Executor uses Docker API (`copyArchiveFromContainerCmd`) to copy artifact files from container to Job Executor's memory
3. **Artifact Upload**: Job Executor uploads collected artifacts to MinIO using MinioClient
4. **Why Job Executor Collects and Uploads**: 
   - Job containers are ephemeral and cleaned up after execution
   - Artifacts are files in container filesystem, need to be copied out
   - Job Executor has MinIO client access and network connectivity
   - Job Executor manages the artifact lifecycle (collect → store → retrieve)

**Connection Method:**
- **Protocol**: HTTP/HTTPS via MinioClient (Java SDK)
- **From K8s Pods**: Uses `host.minikube.internal:9000` to access MinIO on host machine
- **Client Initialization**: MinioClient initialized in `MinioLogStorageService`, `ArtifactCollector`, and `ArtifactDownloader`

**Benefits:**
- **Persistent Storage**: Logs and artifacts stored outside container lifecycle
- **Artifact Sharing**: Enables artifact sharing between jobs via dependencies
- **Log Access**: Provides persistent log storage for debugging and auditing
- **Scalability**: Object storage scales independently from compute resources

### Kubernetes Job Executor Architecture

#### **DinD Sidecar Pattern with Concurrent Processing**
The Kubernetes job executor uses a single pod with configured concurrent consumers and DinD sidecar:

**Job Processing Flow:**
1. **Job Executor**: Configured concurrent consumers (6-10 threads) pull jobs from RabbitMQ queue
2. **Parallel Processing**: Each concurrent consumer thread processes jobs independently
3. **DinD Communication**: Job Executor creates job containers via `DOCKER_HOST=tcp://localhost:2375`
4. **Container Execution**: DinD sidecar runs job containers in isolation
5. **Artifact Collection**: Job Executor uses Docker API to copy artifacts from container (before cleanup)
6. **Artifact Upload**: Job Executor uploads collected artifacts to MinIO
7. **Result Storage**: Job Executor stores results and status updates to PostgreSQL

**Benefits:**
- **Concurrent Execution**: Multiple jobs execute in parallel within a single pod
- **Isolated Execution**: Each job runs in its own container via DinD
- **Low Latency**: DinD sidecar communication via localhost (no network overhead)
- **Resource Efficiency**: Single pod with configured concurrent consumers vs multiple pods
- **Fault Tolerance**: Failed jobs are handled gracefully, pod can be restarted
- **Scalability**: Can scale by increasing concurrent consumer count (configuration) or adding more pods

### Service Responsibilities

#### **CLI Tool (Local)**
- **Purpose**: User interface and local pipeline validation with real-time feedback
- **Functions**: 
  - User input handling and command processing
  - Local pipeline YAML validation
  - HTTP client for service communication
  - Local file system operations
  - **Immediate return with run number**
  - **On-demand status query via `cicd status` command**
  - **Status display and results presentation**
  - User feedback and error reporting
- **Connections**:
  - **Pipeline Service**: HTTP requests for pipeline execution and status queries
  - **Local File System**: Read pipeline files and configuration

#### **Pipeline Service (Kubernetes)**
- **Purpose**: Pipeline management, orchestration, and HTTP API with real-time status tracking
- **Deployment**: 
  - **Kubernetes (Recommended)**: Kubernetes Pod using Docker Hub image (`linmengl28/cicd-pipeline-service:latest`)
  - **Local (Development)**: Standalone JAR (optional)
- **Architecture**: 
  - **Pipeline Service Pod**: Single pod running Pipeline Service container
  - **External Service Access**: Connects to PostgreSQL and RabbitMQ running outside Kubernetes
- **Functions**: 
  - HTTP API for pipeline operations
  - Pipeline execution planning and orchestration
  - Job queuing and publishing to RabbitMQ (external service)
  - **Job status tracking and updates**
  - **Status query API for CLI**
  - **Execution status management**
  - Report generation and data aggregation
  - Data persistence and querying
  - Authentication and authorization
- **Connections**:
  - **PostgreSQL Database (External)**: Store and query all data including job status
  - **RabbitMQ (External)**: Publish jobs to queue
  - **CLI**: HTTP API for pipeline execution and status queries

#### **Job Executor Service (Kubernetes)**
- **Purpose**: Job processing with configured concurrent consumers and Docker-in-Docker sidecar
- **Deployment**: 
  - **Kubernetes (Recommended)**: Docker Hub image (`linmengl28/cicd-job-executor-service:latest`) with DinD sidecar
  - **Local (Development)**: Standalone JAR or Docker container
- **Architecture**: 
  - **Job Executor Container**: Spring Boot service with concurrent RabbitMQ consumers (6-10 threads)
  - **DinD Sidecar Container**: Docker-in-Docker daemon for job container execution
  - **Single Pod**: Both containers run in the same pod for low-latency communication
- **Functions**: 
  - Configured concurrent consumers (6-10 threads) pull jobs from RabbitMQ queue (parallel processing)
  - Create and manage job containers via DinD sidecar (`DOCKER_HOST=tcp://localhost:2375`)
  - Execute jobs in isolated containers
  - **Update job status in real-time** (PENDING → RUNNING → SUCCESS/FAILED/SKIPPED)
  - **Store job results, logs, and final status to PostgreSQL**
  - **Upload job logs to MinIO** (optional, for persistent log storage)
  - **Collect artifacts from job containers** (using Docker API `copyArchiveFromContainerCmd`)
  - **Upload artifacts to MinIO** (after collecting from containers)
  - **Download artifacts from MinIO** (for jobs with dependencies, copy to job containers)
- **Connections**:
  - **Job Executor ↔ RabbitMQ**: Pulls jobs from queue via configured concurrent consumers (threads)
  - **Job Executor ↔ DinD Sidecar**: Creates and manages job containers via localhost
  - **DinD Sidecar → Job Containers**: Runs job containers in isolation
  - **Job Executor ↔ PostgreSQL Database**: Store job results and status updates
  - **Job Executor ↔ MinIO (External)**: Upload logs and artifacts, download artifacts (HTTP API via MinioClient)
- **Deployment**: Runs as Kubernetes Deployment within K8s cluster (Minikube)

### Asynchronous Execution Pattern

#### **Immediate Return with On-Demand Status Query**
The system provides an asynchronous execution pattern where pipeline execution starts immediately and continues in the background:

**Job Status Lifecycle:**
1. **PENDING**: Job submitted to queue, waiting for processing
2. **RUNNING**: Job picked up by K8s pod, currently executing
3. **SUCCESS**: Job completed successfully with results
4. **FAILED**: Job failed with error details
5. **SKIPPED**: Job skipped due to early termination (previous job/stage/pipeline failure)

**CLI Execution Flow:**
- **Immediate Return**: CLI returns run number immediately after pipeline submission
- **Asynchronous Processing**: Jobs execute in background via Job Executor
- **On-Demand Status Query**: Users can query status using `cicd status` command
- **Status Display**: Detailed status information available when requested

**Job Status Details:**
- **PENDING**: Job submitted to queue, waiting for processing
- **RUNNING**: Job picked up by Job Executor, currently executing in container
- **SUCCESS**: Job completed successfully with results
- **FAILED**: Job failed during execution with error details
- **SKIPPED**: Job skipped due to early termination (previous job/stage/pipeline failure)

**User Experience Benefits:**
- **Fast Response**: CLI returns immediately without waiting for job completion
- **Non-Blocking**: Users can continue working while jobs execute
- **Flexible Monitoring**: Query status when needed using separate command
- **Clear Status**: Detailed status information available on-demand (including SKIPPED jobs)
- **Background Execution**: Jobs continue processing independently
- **Early Termination Visibility**: SKIPPED status clearly indicates jobs that were not executed due to failures

### System Benefits

#### **Distributed and Scalable Architecture**
- **Local CLI**: Fast local validation and immediate return with run number
- **Kubernetes Services**: Both Pipeline Service and Job Executor run as K8s Pods for centralized management
- **Kubernetes Execution**: Scalable and resource-efficient job processing with DinD sidecar
- **External Services**: RabbitMQ, PostgreSQL, and MinIO run outside K8s for flexibility and management
- **Docker Hub Integration**: Pre-built images eliminate need for local builds
- **Concurrent Processing**: Job Executor configured with concurrent consumers (6-10 threads) enables parallel job execution
- **HTTP API**: Standard RESTful communication with on-demand status queries
- **Asynchronous Execution**: Immediate return with background job processing
- **Cloud-Native**: Leverages Kubernetes for production scalability
- **Easy Deployment**: `make k8s-up-dockerhub` for one-command deployment

#### **Clear Separation of Concerns**
- **Local Processing**: CLI handles user input, local validation, and immediate return
- **Kubernetes Services**: Pipeline Service and Job Executor Pods manage pipeline lifecycle and execution
- **External Services**: RabbitMQ and PostgreSQL provide messaging and data persistence outside K8s
- **Scalable Execution**: Kubernetes Deployments with DinD sidecar for isolated job execution
- **Standard Protocols**: HTTP for service communication and on-demand status queries
- **Asynchronous User Experience**: Immediate return with background execution
- **Modular Design**: Independent deployment and scaling of components
- **Deployment Flexibility**: Kubernetes (recommended), Docker Compose (alternative), or Local (development)


### System Limitations

#### **Infrastructure Dependencies**
- **Kubernetes Required (Recommended)**: System requires K8s cluster (Minikube) for Pipeline Service and Job Executor
  - **Alternative**: Docker Compose deployment available for simpler setup
- **Network Dependency**: CLI requires network access to Pipeline Service (K8s Pod)
- **Service Availability**: Pipeline Service Pod must be available for CLI operations
- **K8s Cluster Management**: Requires Kubernetes expertise for deployment (Minikube simplifies this)
- **External Services**: PostgreSQL and RabbitMQ must be accessible from K8s pods (external services)
- **Docker Hub Access**: Requires internet access to pull Docker images (or use local builds)

#### **Performance Considerations**
- **Network Latency**: HTTP calls between CLI and service add latency
- **Queue Processing**: RabbitMQ performance affects job processing speed
- **Database Bottleneck**: PostgreSQL performance constraints
- **K8s Resource Limits**: Job execution limited by cluster resources

#### **Operational Complexity**
- **Distributed System**: Multiple components to monitor and maintain
- **K8s Management**: Requires Kubernetes cluster administration
- **Service Discovery**: CLI must know service endpoint
- **Network Configuration**: Firewall and network policies required

### Future Enhancements

#### **Phase 1: Enhanced CLI Features**
- Add offline mode for basic validation
- Implement CLI configuration management
- Add progress indicators and real-time updates
- **Benefits**: Better user experience, reduced network dependency

#### **Phase 2: Advanced Kubernetes Features**
- Implement Horizontal Pod Autoscaler (HPA)
- Add custom resource definitions (CRDs)
- Implement operator pattern for job management
- **Benefits**: Better resource utilization, automated scaling

#### **Phase 3: Caching and Performance**
- Deploy Redis for caching layer
- Implement job result caching
- Add CDN for static assets
- **Benefits**: Improved performance, reduced database load
