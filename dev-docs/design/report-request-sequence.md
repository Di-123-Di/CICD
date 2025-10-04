# Report Request Sequence Diagram

This document describes the sequence of interactions when processing a report request for pipeline execution data.

## Use Case: Successful Report Generation

The following sequence diagram shows the complete flow when a user requests any type of report (job, stage, or pipeline) with valid inputs and successful report generation.

```mermaid
sequenceDiagram
    participant User
    participant CLI
    participant Ingress as Ingress Controller
    participant ReportPod as Report Pod
    participant Database as PostgreSQL Database
    participant Cache as Redis Cache
    participant Formatter as Report Formatter
    
    Note over User: User can request any report type
    User->>CLI: cicd report --type=pipeline --id=exec-123
    Note over User: OR: cicd report --type=stage --id=stage-456
    Note over User: OR: cicd report --type=job --id=job-789
    
    CLI->>Ingress: GET /reports/{type}/{id}
    Ingress->>ReportPod: getReport(type, id)
    
    Note over ReportPod: Validate request parameters
    ReportPod->>ReportPod: validateRequest(type, id)
    ReportPod->>ReportPod: validateReportType()
    ReportPod->>ReportPod: validateReportId()
    
    alt Valid request
        Note over ReportPod: Check cache for report
        ReportPod->>Cache: getCachedReport(type, id)
        Cache-->>ReportPod: CachedReport or null
        
        alt Report not in cache
            alt Report type is pipeline
                Note over ReportPod: Check for stored pipeline report
                ReportPod->>Database: getStoredReport(executionId)
                Database-->>ReportPod: StoredReport or null
                
                alt Stored report exists
                    Note over ReportPod: Use stored report
                    ReportPod->>ReportPod: report = storedReport
                else No stored report
                    Note over ReportPod: Generate new pipeline report
                    ReportPod->>Database: getExecutionData(type, id)
                    Database-->>ReportPod: ExecutionData
                    ReportPod->>ReportPod: generateReport(type, executionData)
                    ReportPod->>ReportPod: aggregateMetrics()
                    ReportPod->>ReportPod: calculateStatistics()
                    ReportPod->>ReportPod: createRawReport()
                    ReportPod->>Database: storeExecutionReport(executionId, rawReport)
                    Database-->>ReportPod: Report stored
                end
            else Report type is stage or job
                Note over ReportPod: Generate stage/job report from data
                ReportPod->>Database: getExecutionData(type, id)
                Database-->>ReportPod: ExecutionData
                ReportPod->>ReportPod: generateReport(type, executionData)
                ReportPod->>ReportPod: aggregateMetrics()
                ReportPod->>ReportPod: calculateStatistics()
                ReportPod->>ReportPod: createRawReport()
            end
            
            Note over ReportPod: Format report for display
            ReportPod->>Formatter: formatForDisplay(report, format)
            Formatter->>Formatter: applyTemplate(type)
            Formatter->>Formatter: formatOutput()
            Formatter-->>ReportPod: FormattedOutput
            
            Note over ReportPod: Cache formatted report
            ReportPod->>Cache: cacheReport(type, id, formatted)
            Cache-->>ReportPod: Report cached
            
        else Report in cache
            Note over ReportPod: Use cached report
            ReportPod->>ReportPod: formatted = cachedReport
        end
        
        Note over ReportPod: Return report to user
        ReportPod-->>Ingress: ReportResponse(formatted)
        Ingress-->>CLI: Report data
        CLI->>User: Display report (Pipeline/Stage/Job)
        
    else Invalid request
        ReportPod-->>Ingress: ErrorResponse(validationErrors)
        Ingress-->>CLI: Error response
        CLI->>User: Error message
    end
```

## Components Description

- **User**: The end user requesting a report (pipeline, stage, or job)
- **CLI Application**: Main application entry point that communicates with the distributed system
- **Ingress Controller**: Routes report requests to the Report Pod and handles load balancing
- **Report Pod**: Generates and manages reports from execution data with metrics and statistics
- **PostgreSQL Database**: Persistent storage for execution data and reports
- **Redis Cache**: High-performance cache for generated reports
- **Report Formatter**: Formats reports for different output types (JSON, HTML, PDF, etc.)

## Data Flow

1. **Input**: Report request parameters (type: pipeline/stage/job, ID, format, etc.) sent via CLI
2. **Routing**: CLI sends request to Ingress Controller via HTTP/REST
3. **Processing**: Ingress routes to Report Pod for report generation
4. **Validation**: Report Pod validates request parameters and report type
5. **Caching**: Check Redis cache for existing cached report
6. **Report Retrieval Strategy**:
   - **Pipeline Reports**: Check for stored report in database first (generated during execution)
   - **Stage/Job Reports**: Query execution data and generate report on-demand
7. **Report Generation** (if needed): Report Pod generates report from raw data with:
   - Aggregated metrics and statistics
   - Execution timelines and durations
   - Success/failure rates
   - Resource utilization
8. **Formatting**: Format report for output using appropriate template
9. **Caching**: Store generated report in Redis cache for future requests
10. **Response**: Report data returned through Ingress to CLI to User
