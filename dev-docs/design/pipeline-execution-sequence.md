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
        par Concurrent job processing (same level, different pipelines)
            JobExecutor->>RabbitMQ: consumeJob() (Consumer 1)
            RabbitMQ-->>JobExecutor: Job message (Pipeline A, Stage 1, Level 1)
            
            alt Job should be skipped (previous failure detected)
                Note over JobExecutor: Check failure status
                JobExecutor->>JobExecutor: shouldSkipJob() checks failedPipelines/failedStages
                JobExecutor->>PostgreSQL: updateJobStatus(jobId, "SKIPPED")
                PostgreSQL-->>JobExecutor: Job status updated
                Note over JobExecutor: Job skipped, no Docker container created
            else Job can execute
                JobExecutor->>PostgreSQL: updateJobStatus(jobId, "RUNNING")
                PostgreSQL-->>JobExecutor: Job status updated
                
                Note over JobExecutor,DinD: Execute job in container
                JobExecutor->>DinD: Create container via DOCKER_HOST
                DinD->>DinD: Create job container
                DinD->>DinD: Execute job script in container
                DinD-->>JobExecutor: Container execution result
                
                alt Job execution failed
                    JobExecutor->>JobExecutor: markJobAsFailed()
                    JobExecutor->>JobExecutor: markStageAsFailed() + markPipelineAsFailed()
                    JobExecutor->>PostgreSQL: updateJobStatus(jobId, "FAILED")
                    PostgreSQL-->>JobExecutor: Job status updated
                    Note over JobExecutor: Future jobs from this pipeline/stage will be skipped
                else Job execution succeeded
                    JobExecutor->>PostgreSQL: updateJobStatus(jobId, "SUCCESS", endTime)
                    PostgreSQL-->>JobExecutor: Job status updated
                    Note over JobExecutor: Job execution details (output, error, exitCode) are stored in JobExecutionResponse but only status and endTime are persisted to database. Logs are uploaded to MinIO separately.
                end
            end
        and
            JobExecutor->>RabbitMQ: consumeJob() (Consumer 2)
            RabbitMQ-->>JobExecutor: Job message (Pipeline B, Stage 1, Level 1)
            Note over JobExecutor: ... (parallel processing across pipelines)
        end
        
        Note over PipelineService: Wait for level completion before submitting next level
        PipelineService->>PipelineService: waitForLevelCompletion() (polls database every 2s)
        alt Level completed successfully
            PipelineService->>RabbitMQ: publishJob() (Next level jobs)
        else Level completed with failure
            PipelineService->>PipelineService: Stop submitting remaining levels
            Note over PipelineService: Mark stage/pipeline as FAILED
            PipelineService->>PostgreSQL: updateStageStatus(stageId, "FAILED")
            PipelineService->>PostgreSQL: updatePipelineStatus(pipelineId, "FAILED")
        end
        
        Note over PipelineService: Update final pipeline status when all jobs complete
        PipelineService->>PostgreSQL: updatePipelineStatus(executionId, "SUCCESS" or "FAILED")
        PostgreSQL-->>PipelineService: Pipeline status updated
        
        Note over User,CLI: User can query status on-demand (no report generated automatically)
        User->>CLI: cicd status pipeline.yaml --run runNumber
        CLI->>PipelineService: HTTP GET /api/pipelines/{pipelineName}/status/{runNumber}
        PipelineService->>PostgreSQL: queryPipelineStatus(pipelineName, runNumber)
        PostgreSQL-->>PipelineService: PipelineStatus, StageStatuses, JobStatuses
        PipelineService-->>CLI: HTTP 200 OK<br/>(status, stageStatuses, jobStatuses)
        CLI-->>User: Display execution status (no report generated)
        
        Note over User,CLI: User can request report separately when needed
        User->>CLI: cicd report pipeline.yaml --run runNumber
        CLI->>PipelineService: HTTP GET /api/pipelines/{pipelineName}/report/{runNumber}
        PipelineService->>PostgreSQL: queryExecutionData(pipelineName, runNumber)
        PostgreSQL-->>PipelineService: Execution data (jobs, stages, statuses)
        PipelineService->>PipelineService: generateReport() (on-demand generation)
        PipelineService->>PipelineService: aggregateResults()
        PipelineService->>PipelineService: formatReport()
        PipelineService-->>CLI: HTTP 200 OK<br/>(formatted report)
        CLI-->>User: Display execution report
        
    else Validation failed
        PipelineService-->>CLI: HTTP 400 Bad Request<br/>(ValidationError)
        CLI-->>User: Pipeline validation failed
    end
```

## Execution Model and Parallel Processing

### Execution Levels and Parallel Processing

**Execution Level**:
- Within each stage, jobs are organized into **execution levels** based on dependencies
- **Level 1**: Jobs with no dependencies (can execute immediately)
- **Level 2**: Jobs that depend on Level 1 jobs (wait for Level 1 to complete)
- **Level N**: Jobs that depend on previous levels
- Each level contains jobs that can run **in parallel** (no dependencies between them)

**Parallel Execution Rules**:
1. **Same Pipeline, Same Stage, Same Level**: Jobs can execute in parallel (no dependencies)
2. **Same Pipeline, Same Stage, Different Levels**: Jobs execute sequentially (Level 1 → Level 2 → Level 3)
3. **Same Pipeline, Different Stages**: Stages execute sequentially (Stage 1 completes → Stage 2 starts)
4. **Different Pipelines**: Jobs from different pipelines can execute simultaneously (independent)

**Example**:
```
Pipeline A:
  Stage 1:
    Level 1: [Job A1, Job A2] → Execute in parallel
    Level 2: [Job A3] → Wait for Level 1, then execute
  Stage 2:
    Level 1: [Job A4] → Wait for Stage 1, then execute

Pipeline B:
  Stage 1:
    Level 1: [Job B1] → Can execute simultaneously with Pipeline A
```

### Failure Handling and Early Termination

**When a Job Fails**:
1. **Job Executor** marks job as FAILED in database
2. **Job Executor** updates in-memory failure tracking:
   - `failedPipelines[pipelineName] = true`
   - `failedStages[pipelineName:stageName] = true`
3. **Pipeline Service** detects failure via `waitForLevelCompletion()` polling
4. **Pipeline Service** stops submitting remaining levels to RabbitMQ
5. **Jobs already in RabbitMQ** are handled by Job Executor:
   - When Job Executor receives a job message, it checks `shouldSkipJob()`
   - If pipeline/stage/dependency failed → Job marked as SKIPPED
   - **No Docker container is created** for skipped jobs
   - Job status updated to SKIPPED in database

**Early Termination Flow**:
- **Level 1 job fails** → Level 2 jobs not submitted to RabbitMQ
- **Level 2 job already in queue** → Job Executor skips it (no Docker execution)
- **Stage fails** → Remaining stages not submitted
- **Pipeline fails** → All remaining jobs from that pipeline are skipped

## Data Flow

### Pipeline Execution Data Flow

1. **Input**: YAML pipeline configuration file (local)
2. **Local Validation**: CLI performs initial pipeline validation locally
3. **HTTP Request**: CLI sends pipeline config to Pipeline Service (K8s Pod) via HTTP
4. **Server Validation**: Pipeline Service validates YAML configuration and syntax
5. **Planning**: Execution plan generation with dependency resolution (creates execution levels)
6. **Storage**: Pipeline execution record creation in PostgreSQL (external database)
7. **Queuing**: Jobs published to RabbitMQ queue level by level (external service)
8. **Execution**: Job Executor (K8s Pod) consumes jobs and executes via DinD sidecar
9. **Level Completion**: Pipeline Service waits for level completion before submitting next level
10. **Failure Handling**: Failed jobs trigger early termination, remaining jobs are skipped
11. **Immediate Return**: CLI returns run number immediately, execution continues asynchronously
12. **Background Processing**: Jobs execute in background, status stored in PostgreSQL
13. **Status Updates**: Pipeline Service updates stage/pipeline status based on job results
14. **On-Demand Status Query**: Users can query status using `cicd status` command (no report generated)
15. **On-Demand Report Generation**: Users can request report using `cicd report` command (report generated when requested)
16. **Output**: Execution status displayed when queried, report generated only when explicitly requested

### Key Data Transformations

- **YAML → Parsed Configuration**: Raw YAML converted to structured configuration objects
- **Configuration → Execution Plan**: Dependency resolution and job ordering
- **Execution Plan → Job Queue**: Individual jobs published to RabbitMQ message queue
- **Job Queue → Container Execution**: Jobs consumed by Job Executor and executed in isolated containers via DinD
- **Container Results → Database Storage**: Job results and status stored persistently in PostgreSQL
- **Status Query → CLI Display**: On-demand status queries via HTTP GET requests (no report generation)
- **Report Request → Report Generation**: Reports generated on-demand when user requests via `cicd report` command
- **Database Data → Execution Report**: Aggregated results formatted into reports only when requested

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
- **On-Demand Status Query**: Users query status using `cicd status` command when needed (no report generated)
- **On-Demand Report Generation**: Reports generated only when user explicitly requests via `cicd report` command
- **Execution Levels**: Jobs organized into levels within each stage based on dependencies
- **Parallel Execution**: 
  - Same level jobs execute in parallel (no dependencies)
  - Different pipelines execute simultaneously (independent)
  - Different stages execute sequentially (stage order enforced)
- **Concurrent Processing**: Job Executor uses configured concurrent consumers (6-10 threads) for parallel job execution
- **Failure Handling**: Early termination - failed jobs stop subsequent level/stage execution
- **Job Skipping**: Jobs already in queue are skipped (no Docker execution) if pipeline/stage failed
- **DinD Sidecar Pattern**: Jobs executed in isolated containers via Docker-in-Docker sidecar
- **Container Isolation**: Each job runs in its own container for security and isolation
- **Asynchronous Execution**: Pipeline execution starts immediately and continues in background
- **Flexible Monitoring**: Users can query status on-demand using separate `cicd status` command