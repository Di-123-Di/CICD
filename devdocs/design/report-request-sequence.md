# Report Request Sequence Diagram

This document describes the sequence of interactions when processing a report request for pipeline execution data.

## Use Case: Successful Report Generation

The following sequence diagram shows the complete flow when a user requests any type of report (job, stage, or pipeline) with valid inputs and successful report generation.

```mermaid
sequenceDiagram
    participant User
    participant CLI
    participant ReportCmd as ReportCommand
    participant Validator as Request Validator
    participant Cache as Cache Manager
    participant Database as PostgreSQL Database
    participant ReportGen as Report Generator
    participant Formatter as Report Formatter
    
    Note over User: User can request any report type
    User->>CLI: cicd report --type=pipeline --id=exec-123
    Note over User: OR: cicd report --type=stage --id=stage-456
    Note over User: OR: cicd report --type=job --id=job-789
    
    CLI->>ReportCmd: execute()
    
    Note over ReportCmd: Validate request parameters
    ReportCmd->>Validator: validateRequest(type, id)
    Validator->>Validator: validateReportType()
    Validator->>Validator: validateReportId()
    Validator-->>ReportCmd: ValidationResult
    
    alt Valid request
        Note over ReportCmd: Check cache for report
        ReportCmd->>Cache: getCachedReport(type, id)
        Cache-->>ReportCmd: CachedReport or null
        
        alt Report not in cache
            alt Report type is pipeline
                Note over ReportCmd: Check for stored pipeline report
                ReportCmd->>Database: getStoredReport(executionId)
                Database-->>ReportCmd: StoredReport or null
                
                alt Stored report exists
                    Note over ReportCmd: Use stored report
                    ReportCmd->>ReportCmd: report = storedReport
                else No stored report
                    Note over ReportCmd: Generate new pipeline report
                    ReportCmd->>Database: getExecutionData(type, id)
                    Database-->>ReportCmd: ExecutionData
                    ReportCmd->>ReportGen: generateReport(type, executionData)
                    ReportGen->>ReportGen: aggregateMetrics()
                    ReportGen->>ReportGen: calculateStatistics()
                    ReportGen-->>ReportCmd: RawReport
                    ReportCmd->>Database: storeExecutionReport(executionId, rawReport)
                    Database-->>ReportCmd: Report stored
                end
            else Report type is stage or job
                Note over ReportCmd: Generate stage/job report from data
                ReportCmd->>Database: getExecutionData(type, id)
                Database-->>ReportCmd: ExecutionData
                ReportCmd->>ReportGen: generateReport(type, executionData)
                ReportGen->>ReportGen: aggregateMetrics()
                ReportGen->>ReportGen: calculateStatistics()
                ReportGen-->>ReportCmd: RawReport
            end
            
            Note over ReportCmd: Format report for display
            ReportCmd->>Formatter: formatForDisplay(report, format)
            Formatter->>Formatter: applyTemplate(type)
            Formatter->>Formatter: formatOutput()
            Formatter-->>ReportCmd: FormattedOutput
            
            Note over ReportCmd: Cache formatted report
            ReportCmd->>Cache: cacheReport(type, id, formatted)
            
        else Report in cache
            ReportCmd->>ReportCmd: formatted = cachedReport
        end
        
        Note over ReportCmd: Display report to user
        ReportCmd->>CLI: print(formatted)
        CLI->>User: Display report (Pipeline/Stage/Job)
        
        ReportCmd-->>CLI: Exit code 0
        
    else Invalid request
        ReportCmd->>CLI: printError()
        CLI->>User: Error message
        ReportCmd-->>CLI: Exit code 1
    end
```

## Error Handling Flow

This section shows how the system handles invalid report requests and error conditions.

```mermaid
sequenceDiagram
    participant User as User
    participant CLI as CLI Application
    participant ReportCmd as ReportCommand
    participant ReportParser as Report Request Parser
    participant Validator as Request Validator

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

- **User**: The end user requesting a report (pipeline, stage, or job)
- **CLI Application**: Main application entry point
- **ReportCommand**: Command handler for report functionality
- **Request Validator**: Validates report request against business rules
- **Cache Manager**: Manages report caching for performance
- **PostgreSQL Database**: Persistent storage for execution data and reports
- **Report Generator**: Generates reports from raw execution data with metrics and statistics
- **Report Formatter**: Formats reports for different output types (JSON, HTML, PDF, etc.)

## Data Flow

1. **Input**: Report request parameters (type: pipeline/stage/job, ID, format, etc.)
2. **Validation**: Request is validated for correctness and report type
3. **Caching**: Check for existing cached report
4. **Report Retrieval Strategy**:
   - **Pipeline Reports**: Check for stored report in database first (generated during execution)
   - **Stage/Job Reports**: Query execution data and generate report on-demand
5. **Report Generation** (if needed): Generate report from raw data with:
   - Aggregated metrics and statistics
   - Execution timelines and durations
   - Success/failure rates
   - Resource utilization
6. **Formatting**: Format report for output using appropriate template
7. **Caching**: Store generated report in cache for future requests
8. **Output**: Return formatted report to user
