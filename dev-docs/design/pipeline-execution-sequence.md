# Pipeline Execution Sequence Diagram

This document describes the sequence of interactions when executing a valid YAML pipeline configuration file.

## Run Command (Pipeline Execution)

The following sequence diagram shows the complete flow when a user runs the actual pipeline execution command.

```mermaid
sequenceDiagram
    participant User as User
    participant CLI as CLI Application<br/>(Local)
    participant PipelineService as Pipeline Service<br/>(K8s Pod)
    participant JobExecutor as Job Executor Service<br/>(K8s Pod)
    participant DinD as DinD Sidecar<br/>(K8s Pod)
    participant PostgreSQL as PostgreSQL Database<br/>(External)
    participant RabbitMQ as RabbitMQ<br/>(External)

    User->>CLI: java -jar cicd-cli.jar run pipeline.yaml
    Note over CLI: Local pipeline validation
    CLI->>CLI: validatePipelineYaml(pipelineConfig)
    
    CLI->>PipelineService: HTTP POST /api/pipelines/run<br/>(pipelineConfig)
    
    Note over PipelineService: Parse and validate YAML configuration
    PipelineService->>PipelineService: parseYamlConfiguration(pipelineConfig)
    PipelineService->>PipelineService: validateYamlSyntax()
    PipelineService->>PipelineService: validateStages()
    PipelineService->>PipelineService: validateJobs()
    PipelineService->>PipelineService: validateJobReferences()
    PipelineService->>PipelineService: validateCircularDependencies()
    PipelineService->>PipelineService: validateTypeMismatches()
    
    alt Validation successful
        Note over PipelineService: Generate execution plan
        PipelineService->>PipelineService: buildDependencyGraph()
        PipelineService->>PipelineService: topologicalSort()
        PipelineService->>PipelineService: createExecutionStages()
        
        Note over PipelineService: Store pipeline execution record
        PipelineService->>PostgreSQL: createPipelineExecution(pipelineConfig, executionPlan)
        PostgreSQL-->>PipelineService: executionId
        
        Note over PipelineService: Publish jobs to queue
        loop For each job in execution plan
            PipelineService->>RabbitMQ: publishJob(job)
            RabbitMQ-->>PipelineService: Job queued
        end
        
        PipelineService-->>CLI: HTTP 200 OK<br/>(executionId, runNumber, status: PENDING)
        CLI-->>User: PipelineName run: runNumber<br/>(Immediately return, execution continues in background)
        
        Note over JobExecutor: Consume and process jobs (concurrent consumers)
        par Concurrent job processing
            JobExecutor->>RabbitMQ: consumeJob() (Consumer 1)
            RabbitMQ-->>JobExecutor: Job message
            JobExecutor->>PostgreSQL: updateJobStatus(jobId, "RUNNING")
            PostgreSQL-->>JobExecutor: Job status updated
            
            Note over JobExecutor,DinD: Execute job in container
            JobExecutor->>DinD: Create container via DOCKER_HOST
            DinD->>DinD: Create job container
            DinD->>DinD: Execute job script in container
            DinD-->>JobExecutor: Container execution result
            
            JobExecutor->>PostgreSQL: updateJobResult(jobId, jobResult)
            PostgreSQL-->>JobExecutor: Job result stored
            JobExecutor->>PostgreSQL: updateJobStatus(jobId, "SUCCESS/FAILED")
            PostgreSQL-->>JobExecutor: Final job status updated
        and
            JobExecutor->>RabbitMQ: consumeJob() (Consumer 2)
            RabbitMQ-->>JobExecutor: Job message
            Note over JobExecutor: ... (parallel processing)
        end
        
        Note over PipelineService: Generate execution report (when all jobs complete)
        PipelineService->>PostgreSQL: queryJobResults(executionId)
        PostgreSQL-->>PipelineService: Job results
        PipelineService->>PipelineService: aggregateResults()
        PipelineService->>PipelineService: generateExecutionReport()
        
        Note over PipelineService: Store execution report
        PipelineService->>PostgreSQL: storeExecutionReport(executionId, report)
        PostgreSQL-->>PipelineService: Report stored
        
        PipelineService->>PostgreSQL: updatePipelineStatus(executionId, "COMPLETED")
        PostgreSQL-->>PipelineService: Pipeline status updated
        
        Note over User,CLI: User can query status on-demand
        User->>CLI: cicd status pipeline.yaml --run runNumber
        CLI->>PipelineService: HTTP GET /api/pipelines/{executionId}/status
        PipelineService->>PostgreSQL: queryPipelineStatus(executionId)
        PostgreSQL-->>PipelineService: PipelineStatus (COMPLETED)
        PipelineService-->>CLI: HTTP 200 OK<br/>(status: COMPLETED, results)
        CLI-->>User: Display execution status and results
        
    else Validation failed
        PipelineService-->>CLI: HTTP 400 Bad Request<br/>(ValidationError)
        CLI-->>User: Pipeline validation failed
    end
```

## Data Flow

### Pipeline Execution Data Flow

1. **Input**: YAML pipeline configuration file (local)
2. **Local Validation**: CLI performs initial pipeline validation locally
3. **HTTP Request**: CLI sends pipeline config to Pipeline Service (K8s Pod) via HTTP
4. **Server Validation**: Pipeline Service validates YAML configuration and syntax
5. **Planning**: Execution plan generation with dependency resolution
6. **Storage**: Pipeline execution record creation in PostgreSQL (external database)
7. **Queuing**: Job publishing to RabbitMQ queue (external service)
8. **Execution**: Job Executor (K8s Pod) consumes jobs and executes via DinD sidecar
9. **Immediate Return**: CLI returns run number immediately, execution continues asynchronously
10. **Background Processing**: Jobs execute in background, status stored in PostgreSQL
11. **Reporting**: Execution report generation and storage
12. **On-Demand Status Query**: Users can query status using `cicd status` command
13. **Output**: Execution summary and results displayed when status is queried

### Key Data Transformations

- **YAML → Parsed Configuration**: Raw YAML converted to structured configuration objects
- **Configuration → Execution Plan**: Dependency resolution and job ordering
- **Execution Plan → Job Queue**: Individual jobs published to RabbitMQ message queue
- **Job Queue → Container Execution**: Jobs consumed by Job Executor and executed in isolated containers via DinD
- **Container Results → Database Storage**: Job results and status stored persistently in PostgreSQL
- **Database Data → Execution Report**: Aggregated results formatted into reports
- **Status Query → CLI Display**: On-demand status queries via HTTP GET requests

## System Components Description

#### **System Architecture Components**
- **User**: The end user executing the CLI command
- **CLI Application (Local)**: Local Java application handling user input, validation, and immediate return with run number
- **Pipeline Service (K8s Pod)**: Kubernetes Pod providing HTTP API for pipeline management and orchestration
- **Job Executor Service (K8s Pod)**: Kubernetes Pod with concurrent consumers for job processing
- **DinD Sidecar (K8s Pod)**: Docker-in-Docker sidecar container for isolated job execution
- **PostgreSQL Database (External)**: External database for data persistence
- **RabbitMQ (External)**: External message queue for job processing

#### **Key System Features**
- **Kubernetes Deployment**: Pipeline Service and Job Executor run as K8s Pods
- **HTTP API Communication**: CLI communicates with Pipeline Service via RESTful HTTP API
- **External Services**: PostgreSQL and RabbitMQ run outside Kubernetes cluster
- **Immediate Return**: CLI returns run number immediately after pipeline submission
- **On-Demand Status Query**: Users query status using `cicd status` command when needed
- **Concurrent Processing**: Job Executor uses multiple RabbitMQ consumers (6-10 threads) for parallel job execution
- **DinD Sidecar Pattern**: Jobs executed in isolated containers via Docker-in-Docker sidecar
- **Container Isolation**: Each job runs in its own container for security and isolation
- **Asynchronous Execution**: Pipeline execution starts immediately and continues in background
- **Flexible Monitoring**: Users can query status on-demand using separate `cicd status` command