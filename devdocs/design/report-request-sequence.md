# Report Request Sequence Diagram

This document describes the sequence of interactions when processing a report request for pipeline execution data.

## Use Case: Successful Report Generation

The following sequence diagram shows the complete flow when a user requests a report (job, stage, or pipeline) with valid inputs and successful report generation.

```mermaid
sequenceDiagram
    participant User as User
    participant CLI as CLI Application
    participant ReportCmd as ReportCommand
    participant ReportParser as Report Request Parser
    participant Validator as Request Validator
    participant QueryEngine as Query Engine
    participant Datastore as Data Store
    participant ReportGen as Report Generator
    participant Formatter as Report Formatter
    participant Cache as Cache Manager

    User->>CLI: java -jar cicd-cli.jar report --type=pipeline --id=123
    CLI->>ReportCmd: execute()
    
    Note over ReportCmd: Parse report request parameters
    ReportCmd->>ReportParser: parseRequest(args)
    ReportParser->>ReportParser: validateReportType()
    ReportParser->>ReportParser: validateReportId()
    ReportParser->>ReportParser: validateDateRange()
    ReportParser-->>ReportCmd: ReportRequest
    
    Note over ReportCmd: Validate request parameters
    ReportCmd->>Validator: validateRequest(reportRequest)
    Validator->>Validator: validateReportType(reportType)
    Validator->>Validator: validateReportId(reportId)
    Validator->>Validator: validatePermissions(user, reportId)
    Validator-->>ReportCmd: ValidationResult<ReportRequest>
    
    alt Request validation successful
        Note over ReportCmd: Check cache for existing report
        ReportCmd->>Cache: getCachedReport(reportKey)
        Cache-->>ReportCmd: CachedReport or null
        
        alt Report not in cache
            Note over ReportCmd: Query data store for report data
            ReportCmd->>QueryEngine: queryReportData(reportRequest)
            
            alt Report type is pipeline
                QueryEngine->>Datastore: queryPipelineExecution(pipelineId)
                Datastore-->>QueryEngine: PipelineExecutionData
                
                QueryEngine->>Datastore: queryStagesForPipeline(pipelineId)
                Datastore-->>QueryEngine: StageExecutionData[]
                
                loop For each stage
                    QueryEngine->>Datastore: queryJobsForStage(stageId)
                    Datastore-->>QueryEngine: JobExecutionData[]
                end
                
            else Report type is stage
                QueryEngine->>Datastore: queryStageExecution(stageId)
                Datastore-->>QueryEngine: StageExecutionData
                
                QueryEngine->>Datastore: queryJobsForStage(stageId)
                Datastore-->>QueryEngine: JobExecutionData[]
                
            else Report type is job
                QueryEngine->>Datastore: queryJobExecution(jobId)
                Datastore-->>QueryEngine: JobExecutionData
                
                QueryEngine->>Datastore: queryJobLogs(jobId)
                Datastore-->>QueryEngine: JobLogData[]
            end
            
            QueryEngine-->>ReportCmd: ReportData
            
            Note over ReportCmd: Generate report from data
            ReportCmd->>ReportGen: generateReport(reportData, reportType)
            ReportGen->>ReportGen: calculateMetrics()
            ReportGen->>ReportGen: aggregateStatistics()
            ReportGen->>ReportGen: generateCharts()
            ReportGen-->>ReportCmd: RawReport
            
            Note over ReportCmd: Format report for output
            ReportCmd->>Formatter: formatReport(rawReport, outputFormat)
            Formatter->>Formatter: applyTemplate()
            Formatter->>Formatter: generateOutput()
            Formatter-->>ReportCmd: FormattedReport
            
            Note over ReportCmd: Cache the generated report
            ReportCmd->>Cache: cacheReport(reportKey, formattedReport)
            Cache-->>ReportCmd: Cache stored
            
            Note over ReportCmd: Store report in data store
            ReportCmd->>Datastore: storeReport(reportId, formattedReport)
            Datastore-->>ReportCmd: Report stored
            
        else Report found in cache
            Note over ReportCmd: Use cached report
            ReportCmd->>ReportCmd: formattedReport = cachedReport
        end
        
        Note over ReportCmd: Output report to user
        ReportCmd->>CLI: printReport(formattedReport)
        CLI->>User: Display formatted report
        
        ReportCmd-->>CLI: Exit code 0
        
    else Request validation failed
        ReportCmd->>ReportCmd: printValidationErrors(errors)
        ReportCmd-->>CLI: Exit code 1
    end
    
    CLI-->>User: Process completed
```

## Alternative Report Request Flow (Error Handling)

```mermaid
sequenceDiagram
    participant User as User
    participant CLI as CLI Application
    participant ReportCmd as ReportCommand
    participant ReportParser as Report Request Parser
    participant Validator as Request Validator
    participant QueryEngine as Query Engine
    participant Datastore as Data Store

    User->>CLI: java -jar cicd-cli.jar report --type=invalid --id=999
    CLI->>ReportCmd: execute()
    
    ReportCmd->>ReportParser: parseRequest(args)
    ReportParser-->>ReportCmd: ReportRequest
    
    ReportCmd->>Validator: validateRequest(reportRequest)
    Validator->>Validator: validateReportType("invalid")
    Note over Validator: Report type validation fails
    Validator-->>ReportCmd: ValidationResult<Error>
    
    ReportCmd->>ReportCmd: printValidationErrors(errors)
    ReportCmd-->>CLI: Exit code 1
    CLI-->>User: Error: Invalid report type
```

## Components Description

- **User**: The end user requesting a report
- **CLI Application**: Main application entry point
- **ReportCommand**: Command handler for report functionality
- **Report Request Parser**: Parses and validates report request parameters
- **Request Validator**: Validates report request against business rules
- **Query Engine**: Executes queries against the data store
- **Data Store**: Persistent storage for execution data and reports
- **Report Generator**: Generates reports from raw data
- **Report Formatter**: Formats reports for different output types
- **Cache Manager**: Manages report caching for performance

## Data Flow

1. **Input**: Report request parameters (type, ID, date range, etc.)
2. **Parsing**: Request parameters are parsed and validated
3. **Validation**: Request is validated for correctness and permissions
4. **Caching**: Check for existing cached report
5. **Querying**: If not cached, query data store for relevant data
6. **Generation**: Generate report from raw data with metrics and statistics
7. **Formatting**: Format report for output (JSON, HTML, PDF, etc.)
8. **Caching**: Store generated report in cache
9. **Storage**: Persist report in data store
10. **Output**: Return formatted report to user

## Report Types Supported

- **Pipeline Report**: Complete pipeline execution summary
- **Stage Report**: Individual stage execution details
- **Job Report**: Individual job execution with logs
- **Custom Reports**: User-defined report configurations
