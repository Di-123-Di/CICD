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
```

### System Components

#### **Distributed Architecture**
- **Local CLI**: Handles user input and local pipeline validation
- **Pipeline Service (Kubernetes)**: HTTP API for pipeline management and job orchestration
  - **Deployment**: Kubernetes Pod using Docker Hub image (`linmengl28/cicd-pipeline-service:latest`)
- **Job Executor Service (Kubernetes)**: Scalable job processing using K8s Pod with DinD sidecar
  - **Deployment**: Kubernetes Pod with Job Executor Service + DinD sidecar
  - **Image Source**: Docker Hub (`linmengl28/cicd-job-executor-service:latest`)
  - **Concurrent Processing**: Multiple RabbitMQ consumers for parallel job execution
- **HTTP Communication**: RESTful API between CLI and Pipeline Service (K8s Pod)
- **Asynchronous Job Processing**: RabbitMQ (external service) for job queuing and distribution
- **PostgreSQL Database**: External database for data persistence (local or managed service)
- **Scalable Execution**: Both Pipeline Service and Job Executor run in Kubernetes cluster with Docker-in-Docker for job isolation

### Communication Patterns

#### **Synchronized Request Flow**
1. **User** → **CLI** (local user input and pipeline validation)
2. **CLI** → **Pipeline Service** (HTTP request for pipeline management)
3. **Pipeline Service** → **PostgreSQL Database** (store pipeline execution)
4. **Pipeline Service** → **RabbitMQ** (publish job to queue)
5. **Pipeline Service** → **CLI** (HTTP response with execution ID)
6. **CLI** → **Pipeline Service** (start status polling for job completion)
7. **Job Executor (K8s Pod)** → **RabbitMQ** (consume job from queue via concurrent consumers)
8. **Job Executor** → **DinD Sidecar** (create job container via `DOCKER_HOST=tcp://localhost:2375`)
9. **DinD Sidecar** → **Job Container** (execute job in isolated container)
10. **Job Executor** → **PostgreSQL Database** (store job results, logs, and status updates)
11. **Pipeline Service** → **CLI** (real-time status updates: RUNNING → SUCCESS/FAILED)
12. **CLI** → **User** (display real-time progress and final results)

#### **Key Architecture Features**
- **Distributed Components**: CLI (local), Pipeline Service (K8s Pod), and Job Executor (K8s Pod)
- **HTTP API**: RESTful communication between CLI and Pipeline Service (K8s Pod)
- **Local Validation**: CLI handles initial pipeline validation locally
- **Centralized Management**: Pipeline Service (K8s Pod) manages pipeline lifecycle
- **Kubernetes Deployment**: Both Pipeline Service and Job Executor deployed as K8s Deployments using Docker Hub images
- **External Services**: RabbitMQ and PostgreSQL run outside Kubernetes cluster
- **DinD Sidecar Pattern**: Job Executor uses Docker-in-Docker sidecar for container execution
- **Concurrent Processing**: Multiple RabbitMQ consumers enable parallel job execution
- **Scalable Execution**: Kubernetes for resource management and scaling
- **Synchronized Processing**: Real-time job status updates and user feedback
- **Status Polling**: CLI polls Pipeline Service for job completion status
- **User Experience**: Real-time progress indicators and final results display
- **No Build Required**: Users deploy using pre-built Docker Hub images

### Kubernetes Deployment Architecture

#### **Kubernetes Deployment Model**
- **Pipeline Service**: Deployed as Kubernetes Deployment Pod using Docker Hub image (`linmengl28/cicd-pipeline-service:latest`)
- **Job Executor Service**: Deployed as Kubernetes Deployment Pod with DinD sidecar
- **External Services**: PostgreSQL and RabbitMQ run outside Kubernetes cluster (external services)

**In Our Architecture:**
- **Pipeline Service Pod**: Single pod running Pipeline Service container
- **Job Executor Pod**: Single pod with two containers (Job Executor + DinD sidecar)
- **Concurrent Consumers**: Job Executor uses 6-10 concurrent RabbitMQ consumers for parallel processing
- **DinD Sidecar**: Provides Docker daemon for creating and managing job containers
- **External Service Access**: PostgreSQL and RabbitMQ accessed from K8s pods via external endpoints (host network or service endpoints)

### Kubernetes Job Executor Architecture

#### **DinD Sidecar Pattern with Concurrent Processing**
The Kubernetes job executor uses a single pod with concurrent consumers and DinD sidecar:

**Job Processing Flow:**
1. **Job Executor**: Multiple concurrent consumers pull jobs from RabbitMQ queue
2. **Parallel Processing**: Each consumer processes jobs independently
3. **DinD Communication**: Job Executor creates job containers via `DOCKER_HOST=tcp://localhost:2375`
4. **Container Execution**: DinD sidecar runs job containers in isolation
5. **Result Storage**: Job Executor stores results and status updates to PostgreSQL

**Benefits:**
- **Concurrent Execution**: Multiple jobs execute in parallel within a single pod
- **Isolated Execution**: Each job runs in its own container via DinD
- **Low Latency**: DinD sidecar communication via localhost (no network overhead)
- **Resource Efficiency**: Single pod with multiple consumers vs multiple pods
- **Fault Tolerance**: Failed jobs are handled gracefully, pod can be restarted
- **Scalability**: Can scale by increasing consumer count or adding more pods

### Service Responsibilities

#### **CLI Tool (Local)**
- **Purpose**: User interface and local pipeline validation with real-time feedback
- **Functions**: 
  - User input handling and command processing
  - Local pipeline YAML validation
  - HTTP client for service communication
  - Local file system operations
  - **Real-time job status polling and display**
  - **Progress indicators and status updates**
  - **Final results presentation (SUCCESS/FAILED)**
  - User feedback and error reporting
- **Connections**:
  - **Pipeline Service**: HTTP requests for pipeline management and status polling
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
  - **Real-time job status tracking and updates**
  - **Status polling API for CLI**
  - **Job completion notifications**
  - Report generation and data aggregation
  - Data persistence and querying
  - Authentication and authorization
- **Connections**:
  - **PostgreSQL Database (External)**: Store and query all data including job status
  - **RabbitMQ (External)**: Publish jobs to queue
  - **CLI**: HTTP API for all operations and status polling

#### **Job Executor Service (Kubernetes)**
- **Purpose**: Job processing with concurrent consumers and Docker-in-Docker sidecar
- **Deployment**: 
  - **Kubernetes (Recommended)**: Docker Hub image (`linmengl28/cicd-job-executor-service:latest`) with DinD sidecar
  - **Local (Development)**: Standalone JAR or Docker container
- **Architecture**: 
  - **Job Executor Container**: Spring Boot service with concurrent RabbitMQ consumers (6-10 threads)
  - **DinD Sidecar Container**: Docker-in-Docker daemon for job container execution
  - **Single Pod**: Both containers run in the same pod for low-latency communication
- **Functions**: 
  - Concurrent consumers pull jobs from RabbitMQ queue (parallel processing)
  - Create and manage job containers via DinD sidecar (`DOCKER_HOST=tcp://localhost:2375`)
  - Execute jobs in isolated containers
  - **Update job status in real-time** (PENDING → RUNNING → SUCCESS/FAILED)
  - **Store job results, logs, and final status to PostgreSQL**
  - **Upload logs to MINIO** (optional, for persistent log storage)
- **Connections**:
  - **Job Executor ↔ RabbitMQ**: Pulls jobs from queue via concurrent consumers
  - **Job Executor ↔ DinD Sidecar**: Creates and manages job containers via localhost
  - **DinD Sidecar → Job Containers**: Runs job containers in isolation
  - **Job Executor ↔ PostgreSQL Database**: Store job results and status updates
  - **Job Executor ↔ MINIO**: Upload job logs (optional)
- **Deployment**: Runs as Kubernetes Deployment within K8s cluster (Minikube)

### Synchronized Execution Pattern

#### **Real-Time User Experience**
The system provides a synchronized execution pattern that keeps users informed throughout the entire job lifecycle:

**Job Status Lifecycle:**
1. **PENDING**: Job submitted to queue, waiting for processing
2. **RUNNING**: Job picked up by K8s pod, currently executing
3. **SUCCESS**: Job completed successfully with results
4. **FAILED**: Job failed with error details

**CLI Status Polling:**
- **Polling Interval**: CLI polls service every 2 seconds for status updates
- **Progress Display**: Real-time status updates shown to user
- **Timeout Handling**: Configurable timeout for long-running jobs
- **Error Reporting**: Immediate display of failure reasons and logs

**User Experience Benefits:**
- **Immediate Feedback**: Users see job status changes in real-time
- **No Guessing**: Clear indication when jobs are running vs completed
- **Error Visibility**: Failed jobs show detailed error information
- **Progress Tracking**: Users can see which stage the job is in
- **Synchronized Completion**: CLI waits for final status before returning control

### System Benefits

#### **Distributed and Scalable Architecture**
- **Local CLI**: Fast local validation and user interaction with real-time feedback
- **Kubernetes Services**: Both Pipeline Service and Job Executor run as K8s Pods for centralized management
- **Kubernetes Execution**: Scalable and resource-efficient job processing with DinD sidecar
- **External Services**: RabbitMQ and PostgreSQL run outside K8s for flexibility and management
- **Docker Hub Integration**: Pre-built images eliminate need for local builds
- **Concurrent Processing**: Multiple RabbitMQ consumers enable parallel job execution
- **HTTP API**: Standard RESTful communication with status polling
- **Synchronized Execution**: Real-time job status updates and user feedback
- **Cloud-Native**: Leverages Kubernetes for production scalability
- **Easy Deployment**: `make k8s-up-dockerhub` for one-command deployment

#### **Clear Separation of Concerns**
- **Local Processing**: CLI handles user input, local validation, and real-time status display
- **Kubernetes Services**: Pipeline Service and Job Executor Pods manage pipeline lifecycle and execution
- **External Services**: RabbitMQ and PostgreSQL provide messaging and data persistence outside K8s
- **Scalable Execution**: Kubernetes Deployments with DinD sidecar for isolated job execution
- **Standard Protocols**: HTTP for service communication and status polling
- **Synchronized User Experience**: Real-time feedback and progress tracking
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
