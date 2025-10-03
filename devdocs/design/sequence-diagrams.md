# Sequence Diagrams

This document contains sequence diagrams for the CI/CD pipeline system, showing the interaction flows between different components.

## Overview

The system includes two main use cases that require detailed sequence diagrams:

1. **Pipeline Execution Flow** - Execution of a valid YAML pipeline configuration
2. **Report Request Flow** - Generation of execution reports

## Sequence Diagrams

### 1. Pipeline Execution Sequence

**File**: [pipeline-execution-sequence.md](./pipeline-execution-sequence.md)

**Use Cases**: 
- **Dryrun Command**: Validate and preview pipeline execution (no actual execution)
- **Run Command**: Execute pipeline with database storage and reporting

**Key Components**:
- CLI Application
- DryrunCommand (validation and preview only)
- RunCommand (actual execution with database storage)
- YAML Parser
- Pipeline Validator
- Execution Plan Generator
- Pipeline Executor (Run command only)
- PostgreSQL Database (Run command only)
- Docker Engine (Run command only)
- Report Generator (Run command only)

**Flow Summary**:

**Dryrun Command**:
1. User executes dryrun command with YAML file
2. YAML file is parsed and validated
3. Pipeline configuration is validated
4. Execution plan is generated with dependency resolution
5. YAML execution plan is printed to console

**Run Command**:
1. User executes run command with YAML file
2. YAML file is parsed and validated
3. Pipeline configuration is validated
4. Execution plan is generated with dependency resolution
5. Pipeline execution record created in database
6. Pipeline is executed using Docker containers
7. Job results and status updates stored in database
8. Execution report generated and stored
9. Execution summary printed to console

### 2. Report Request Sequence

**File**: [report-request-sequence.md](./report-request-sequence.md)

**Use Cases**: 
- **Pipeline Report**: Retrieve stored report from database (fast access)
- **Stage Report**: Generate on-demand from execution data
- **Job Report**: Generate on-demand from execution data

**Key Components**:
- CLI Application
- ReportCommand
- Request Validator
- Cache Manager
- PostgreSQL Database
- Report Generator
- Report Formatter

**Flow Summary**:

**Pipeline Reports**:
1. User requests pipeline report with execution ID
2. Request parameters are validated
3. System checks cache for existing report
4. If not cached, checks database for stored report (from execution)
5. If no stored report, generates new report from execution data
6. Report is formatted and cached
7. Formatted report is returned to user

**Stage/Job Reports**:
1. User requests stage or job report with specific ID
2. Request parameters are validated
3. System checks cache for existing report
4. If not cached, queries database for execution data
5. Report is generated on-demand with metrics and statistics
6. Report is formatted and cached
7. Formatted report is returned to user

## Component Interactions

### Pipeline Execution Interactions

**Data Flow Patterns**:
1. **Sequential Processing**: YAML parsing → Validation → Planning → Execution
2. **Dependency Resolution**: Jobs executed based on dependency graph
3. **Database Logging**: Real-time status updates and result storage
4. **Error Handling**: Validation errors prevent execution, execution errors logged

**Communication Patterns**:
1. **Command Pattern**: DryrunCommand and RunCommand encapsulate operations
2. **Parser Pattern**: YAML Parser handles configuration parsing
3. **Validator Pattern**: Pipeline Validator ensures configuration correctness
4. **Generator Pattern**: Execution Plan Generator creates execution order

### Report Request Interactions

**Data Flow Patterns**:
1. **Caching Strategy**: Reports are cached to avoid regeneration
2. **Optimization Strategy**: Pipeline reports use stored data, Stage/Job reports generated on-demand
3. **Synchronous Processing**: Most operations are synchronous with immediate feedback
4. **Error Handling**: Comprehensive error handling at each step

**Communication Patterns**:
1. **Command Pattern**: ReportCommand encapsulates report operations
2. **Validator Pattern**: Request Validator ensures report parameters
3. **Generator Pattern**: Report Generator creates different report types
4. **Formatter Pattern**: Report Formatter handles output formatting



## Performance Considerations

### Pipeline Execution Performance
- **Parallel Processing**: Jobs can execute in parallel when dependencies allow
- **Resource Management**: Docker containers are managed efficiently
- **Database Logging**: Real-time status updates without blocking execution
- **Dependency Resolution**: Efficient topological sorting for job ordering

### Report Request Performance
- **Pipeline Report Optimization**: Stored reports from execution provide instant access
- **On-Demand Generation**: Stage/Job reports generated fresh with latest data
- **Caching Strategy**: Reports are cached to avoid regeneration
- **Data Optimization**: Queries are optimized for performance
