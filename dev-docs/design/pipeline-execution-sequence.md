# Pipeline Execution Sequence Diagram

This document describes the sequence of interactions when executing a valid YAML pipeline configuration file.

## Use Case: Run Command (Pipeline Execution)

The following sequence diagram shows the complete flow when a user runs the actual pipeline execution command. This represents the full system architecture with caching, database storage, and container execution.

```mermaid
sequenceDiagram
    participant User as User
    participant CLI as CLI Application
    participant Ingress as Ingress Controller
    participant PipelinePod as Pipeline Validation Pod
    participant ExecutorPod as Execution Pod
    participant ReportPod as Report Pod
    participant Database as PostgreSQL Database
    participant Docker as Docker Engine
    participant RabbitMQ as RabbitMQ Queue
    participant Cache as Redis Cache

    User->>CLI: java -jar cicd-cli.jar run pipeline.yaml
    CLI->>Ingress: POST /pipeline/run
    Ingress->>PipelinePod: validateAndPlan(pipelineConfig)
    
    Note over PipelinePod: Check cache for parsed configuration
    PipelinePod->>Cache: getCachedConfig(filePath)
    Cache-->>PipelinePod: Cached config or null
    
    alt Configuration not in cache
        Note over PipelinePod: Parse YAML configuration
        PipelinePod->>PipelinePod: parseYamlConfiguration(pipelineConfig)
        PipelinePod->>PipelinePod: validateYamlSyntax()
        
        Note over PipelinePod: Cache parsed configuration
        PipelinePod->>Cache: cacheConfig(filePath, pipelineConfig)
        Cache-->>PipelinePod: Config cached
    else Configuration found in cache
        Note over PipelinePod: Use cached configuration
        PipelinePod->>PipelinePod: useCachedConfig(cachedConfig)
    end
    
    alt YAML parsing successful
        Note over PipelinePod: Check cache for validation results
        PipelinePod->>Cache: getCachedValidation(filePath)
        Cache-->>PipelinePod: Cached validation or null
        
        alt Validation not in cache
            Note over PipelinePod: Validate pipeline configuration
            PipelinePod->>PipelinePod: validateStages()
            PipelinePod->>PipelinePod: validateJobs()
            PipelinePod->>PipelinePod: validateJobReferences()
            PipelinePod->>PipelinePod: validateCircularDependencies()
            PipelinePod->>PipelinePod: validateTypeMismatches()
            
            Note over PipelinePod: Cache validation results
            PipelinePod->>Cache: cacheValidation(filePath, validationResult)
            Cache-->>PipelinePod: Validation cached
            
            Note over PipelinePod: Store validation results in database
            PipelinePod->>Database: storeValidationResult(filePath, validationResult)
            Database-->>PipelinePod: Validation stored
        else Validation found in cache
            Note over PipelinePod: Use cached validation results
            PipelinePod->>PipelinePod: useCachedValidation(cachedValidation)
        end
        
        alt Validation successful
            Note over PipelinePod: Generate execution plan (dependency resolution)
            PipelinePod->>PipelinePod: buildDependencyGraph()
            PipelinePod->>PipelinePod: topologicalSort()
            PipelinePod->>PipelinePod: createExecutionStages()
            
            Note over PipelinePod: Push jobs to RabbitMQ queue
            PipelinePod->>RabbitMQ: publishJobs(executionPlan)
            RabbitMQ-->>PipelinePod: Jobs queued
            
            Note over PipelinePod: Store pipeline execution record
            PipelinePod->>Database: createPipelineExecution(pipelineConfig, executionPlan)
            Database-->>PipelinePod: executionId
            
            PipelinePod-->>Ingress: ExecutionPlan(executionId)
            Ingress-->>CLI: Execution started (executionId)
            CLI-->>User: Pipeline execution started (executionId)
            
            Note over ExecutorPod: Consume jobs from RabbitMQ
            ExecutorPod->>RabbitMQ: consumeJobs()
            RabbitMQ-->>ExecutorPod: Job messages
            
            loop For each job message
                Note over ExecutorPod: Process job execution
                ExecutorPod->>Database: updateJobStatus(jobId, "RUNNING")
                Database-->>ExecutorPod: Job status updated
                
                ExecutorPod->>Docker: pullImage(job.image)
                Docker-->>ExecutorPod: Image ready
                
                ExecutorPod->>Docker: createContainer(job)
                Docker-->>ExecutorPod: Container created
                
                ExecutorPod->>Docker: executeScript(job.script)
                Docker->>Docker: Run job script
                Docker-->>ExecutorPod: JobResult(jobName, exitCode, output, error, duration)
                
                Note over ExecutorPod: Store job execution result
                ExecutorPod->>Database: updateJobResult(jobId, jobResult)
                Database-->>ExecutorPod: Job result stored
                
                ExecutorPod->>Database: updateJobStatus(jobId, jobResult.getStatus())
                Database-->>ExecutorPod: Final job status updated
                
                Note over ExecutorPod: Send execution update to Report Pod
                ExecutorPod->>ReportPod: sendExecutionUpdate(jobResult)
                ReportPod-->>ExecutorPod: Update received
            end
            
            Note over ReportPod: Generate execution report
            ReportPod->>Database: queryJobResults(executionId)
            Database-->>ReportPod: Job results
            ReportPod->>ReportPod: aggregateResults()
            ReportPod->>ReportPod: generateExecutionReport()
            
            Note over ReportPod: Cache and store execution report
            ReportPod->>Cache: cacheExecutionReport(executionId, report)
            Cache-->>ReportPod: Report cached
            
            ReportPod->>Database: storeExecutionReport(executionId, report)
            Database-->>ReportPod: Report stored
            
            ReportPod->>Database: updatePipelineStatus(executionId, "COMPLETED")
            Database-->>ReportPod: Pipeline status updated
            
            ReportPod-->>ExecutorPod: ExecutionReport
            ExecutorPod-->>Ingress: ExecutionResult.SUCCESS
            Ingress-->>CLI: Execution completed
            CLI-->>User: Pipeline execution completed successfully
            
        else Validation failed
            PipelinePod-->>Ingress: ValidationError(errors)
            Ingress-->>CLI: Validation failed
            CLI-->>User: Pipeline validation failed
        end
        
    else YAML parsing failed
        PipelinePod-->>Ingress: ParseError(errors)
        Ingress-->>CLI: Parse failed
        CLI-->>User: Pipeline parsing failed
    end
```

## Components Description

### Run Command Components (Distributed Architecture)
- **User**: The end user executing the CLI command
- **CLI Application**: Main application entry point that communicates with the distributed system
- **Ingress Controller**: Routes requests to appropriate pods and handles load balancing
- **Pipeline Validation Pod**: Validates pipeline configurations and generates execution plans with dependency resolution
- **Execution Pod**: Consumes jobs from RabbitMQ and executes them in Docker containers
- **Report Pod**: Generates execution reports and analytics
- **PostgreSQL Database**: Persistent storage for execution records, job results, and reports
- **Docker Engine**: Container runtime for job execution
- **RabbitMQ Queue**: Job queue for parallel processing and guaranteed delivery
- **Redis Cache**: High-performance cache for configurations, validation results, and reports

## Data Flow

### Run Command Flow (Distributed Pipeline Execution)
1. **Input**: YAML pipeline configuration file sent via CLI
2. **Routing**: CLI sends request to Ingress Controller via HTTP/REST
3. **Pipeline Processing**: Ingress routes to Pipeline Validation Pod
4. **Cache Check**: Pipeline Pod checks Redis cache for parsed configuration and validation results
5. **Parsing**: If not cached, YAML file is parsed into PipelineConfiguration object and cached
6. **Validation**: If not cached, configuration is validated for correctness and dependencies and cached
7. **Planning**: Pipeline Pod generates execution plan with dependency resolution
8. **Job Queuing**: Pipeline Pod pushes jobs to RabbitMQ queue for parallel processing
9. **Database Setup**: Pipeline execution record created in PostgreSQL database
10. **Job Consumption**: Execution Pod consumes jobs from RabbitMQ queue
11. **Container Execution**: Jobs are executed in Docker containers with real-time database logging
12. **Status Updates**: Job results, status updates, and execution metadata stored in database
13. **Report Generation**: Report Pod generates execution report, caches it, and stores in database
14. **Response**: Execution status and results returned through Ingress to CLI to User

