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
- Pipeline Service (JAR)
- Job Consumer Service (JAR)
- PostgreSQL Database (External)
- RabbitMQ (Message Queue)

**Flow Summary**:

**Dryrun Command**:
1. User executes dryrun command with YAML file
2. CLI calls Pipeline Service directly via method call
3. Pipeline Service validates configuration
4. Execution plan is generated with dependency resolution
5. YAML execution plan is returned to CLI

**Run Command**:
1. User executes run command with YAML file
2. CLI calls Pipeline Service directly via method call
3. Pipeline Service validates and plans
4. Pipeline Service publishes jobs to RabbitMQ queue
5. Job Consumer Service consumes jobs from queue and executes internally
6. Job results stored in PostgreSQL database
7. Pipeline Service generates execution report
8. Execution summary returned to CLI

**Key System Features**:
- **No Kubernetes**: Two separate services
- **No HTTP Calls**: Direct method calls within same JVM
- **Simplified Database**: Direct PostgreSQL access without Redis
- **Asynchronous Job Processing**: RabbitMQ for job queuing
- **Two JARs**: Pipeline Service and Job Consumer Service

### 2. Report Request Sequence

**File**: [report-request-sequence.md](./report-request-sequence.md)

**Use Cases**: 
- **Pipeline Report**: Retrieve stored report from database (fast access)
- **Stage Report**: Generate on-demand from execution data
- **Job Report**: Generate on-demand from execution data

**Key Components**:
- CLI Application
- Pipeline Service (Spring Boot)
- PostgreSQL Database (External)
- Report Formatter

**Flow Summary**:

**Report Command**:
1. User executes report command with type and ID
2. CLI calls Pipeline Service directly via method call
3. Pipeline Service validates request parameters
4. Pipeline Service queries PostgreSQL database for execution data
5. Report is generated on-demand from execution data
6. Report is formatted and returned to CLI

**Key Report System Features**:
- **No Kubernetes**: Two separate services
- **No HTTP Calls**: Direct method calls within same JVM
- **Simplified Database**: Direct PostgreSQL access without Redis
- **No Caching Layer**: Reports generated on-demand every time
- **Two JARs**: Pipeline Service and Job Consumer Service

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
1. **On-Demand Generation**: Reports generated when requested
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
- **Asynchronous Processing**: Jobs processed independently via RabbitMQ
- **Internal Execution**: Jobs executed within Job Consumer Service
- **Database Logging**: Real-time status updates without blocking execution
- **Dependency Resolution**: Efficient topological sorting for job ordering

### Report Request Performance
- **On-Demand Generation**: Reports generated when requested
- **Direct Database Access**: No caching layer for simplicity
- **Data Optimization**: Queries are optimized for performance