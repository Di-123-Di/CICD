# CI/CD System API Documentation

This document provides an overview of the REST APIs available in the CI/CD system. For detailed API specifications including request/response schemas, examples, and error codes, please refer to the interactive OpenAPI (Swagger) documentation.

## Table of Contents

- [Overview](#overview)
- [Accessing API Documentation](#accessing-api-documentation)
- [Service Overview](#service-overview)
- [API Endpoints Summary](#api-endpoints-summary)
- [Architecture Notes](#architecture-notes)

## Overview

The CI/CD system consists of two main microservices that provide REST APIs:

1. **Pipeline Service** - Orchestrates pipeline execution, manages job dependencies, and provides reporting capabilities
2. **Job Executor Service** - Executes individual jobs in Docker containers and provides health monitoring

### Communication Architecture

- **Job Execution**: Jobs are published to RabbitMQ message queue by Pipeline Service and consumed asynchronously by Job Executor Service
- **Status Tracking**: Pipeline Service queries PostgreSQL database for execution status (no service-to-service polling)
- **Control Operations**: Pipeline Service uses HTTP API to communicate with Job Executor Service for control operations (e.g., clearing failure tracking)

## Accessing API Documentation

### Prerequisites

**Before accessing Swagger UI, ensure the services are running:**

**Important**: Swagger UI is only available when the services are running. If a service is not running, you cannot access its Swagger UI, even with port forwarding.

### Setting Up Port Forwarding

**Important**: When services run in Kubernetes, you must set up port forwarding to access Swagger UI from your local browser. The services run inside the Kubernetes cluster and are not directly accessible from your local machine.

#### Step-by-Step Instructions

**For Pipeline Service** (Port 8080):

1. Open a terminal window
2. Run the following command:
   ```bash
   kubectl -n cicd port-forward svc/pipeline-service 8080:8080
   ```
3. Keep this terminal window open and running
4. You should see: `Forwarding from 127.0.0.1:8080 -> 8080`

**For Job Executor Service** (Port 8082):

1. Open another terminal window
2. Run the following command:
   ```bash
   kubectl -n cicd port-forward svc/job-executor 8082:8082
   ```
3. Keep this terminal window open and running
4. You should see: `Forwarding from 127.0.0.1:8082 -> 8082`

**To stop port forwarding**: Press `Ctrl+C` in the respective terminal window.

### Interactive OpenAPI Documentation (Swagger UI)

Both services provide interactive OpenAPI documentation where you can:
- View all available endpoints
- See detailed request/response schemas
- Test APIs directly in the browser
- View examples and error codes

#### Pipeline Service
- **Swagger UI**: `http://localhost:8080/api/swagger-ui.html` (requires port forwarding)
- **OpenAPI JSON**: `http://localhost:8080/api/api-docs` (requires port forwarding)

#### Job Executor Service
- **Swagger UI**: `http://localhost:8082/job-executor/swagger-ui.html` (requires port forwarding)
- **OpenAPI JSON**: `http://localhost:8082/job-executor/api-docs` (requires port forwarding)

### OpenAPI Specification

The OpenAPI specifications include:
- **Inputs**: Request body schemas, path parameters, query parameters
- **Outputs**: Response body schemas with examples
- **Errors/Failures**: All possible error responses with status codes and error messages

---

## Service Overview

### Pipeline Service

**Base URL**: `http://localhost:8080/api` (with port forwarding)  
**Port**: `8080`  
**Context Path**: `/api`

**Responsibilities**:
- Pipeline execution orchestration
- Job dependency resolution and ordering
- Execution status tracking and reporting
- Log management and artifact collection

### Job Executor Service

**Base URL**: `http://localhost:8082/job-executor` (with port forwarding)  
**Port**: `8082`  
**Context Path**: `/job-executor`

**Responsibilities**:
- Job execution in Docker containers (via RabbitMQ)
- Health monitoring
- Failure tracking management

**Note**: Job execution is handled through RabbitMQ message queue. Direct HTTP job execution requests are not supported.

---

## API Endpoints Summary

### Pipeline Service APIs

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/api/pipelines/execute` | POST | Execute a pipeline |
| `/api/pipelines/{executionId}/status` | GET | Get execution status by execution ID |
| `/api/pipelines/{pipelineName}/status/{runNumber}` | GET | Get execution status by pipeline name and run number |
| `/api/pipelines/{pipelineName}/status/{runNumber}/detailed` | GET | Get detailed execution status with stages and jobs |
| `/api/pipelines/status?repo={repo}` | GET | Get pipeline runs by repository URL |
| `/api/pipelines/status/pipeline?name={name}` | GET | Get pipeline runs by pipeline name |
| `/api/pipelines/{pipelineName}/report` | GET | Get report for all runs of a pipeline |
| `/api/pipelines/{pipelineName}/report/{runNo}` | GET | Get report for a specific run |
| `/api/pipelines/{pipelineName}/report/{runNo}/{stageName}` | GET | Get report for a specific stage |
| `/api/pipelines/{pipelineName}/report/{runNo}/{stageName}/{jobName}` | GET | Get report for a specific job |
| `/api/pipelines/{pipelineName}/runs/{runNo}/stages/{stageName}/jobs/{jobName}/logs` | GET | Get log links for a job |
| `/api/pipelines/health` | GET | Health check |

**Total**: 12 endpoints

### Job Executor Service APIs

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/job-executor/api/jobs/health` | GET | Health check (used by Kubernetes probes) |
| `/job-executor/api/jobs/clear-failure-tracking/{pipelineName}` | POST | Clear failure tracking for a pipeline (internal API) |

**Total**: 2 endpoints

---

## Architecture Notes

### Job Execution Flow

1. **CLI** → **Pipeline Service** (HTTP): Submit pipeline execution request
2. **Pipeline Service** → **PostgreSQL**: Create pipeline execution record
3. **Pipeline Service** → **RabbitMQ**: Publish jobs to message queue
4. **Pipeline Service** → **CLI** (HTTP): Return execution ID
5. **Job Executor Service** → **RabbitMQ**: Consume job messages
6. **Job Executor Service** → **Docker**: Execute jobs in containers
7. **Job Executor Service** → **PostgreSQL**: Update job execution status
8. **Pipeline Service** → **PostgreSQL**: Query status (no polling of Job Executor Service)

### Key Design Decisions

1. **Asynchronous Job Execution**: Jobs are executed asynchronously via RabbitMQ, not through direct HTTP calls
2. **Database-Driven Status**: Pipeline Service queries the database for status, eliminating the need for service-to-service polling
3. **Early Termination**: Failed pipelines/stages trigger early termination - subsequent jobs are skipped
4. **Failure Tracking**: In-memory failure tracking state must be cleared when starting new pipeline executions

### Important Notes

- **Job Execution**: All job execution is handled through RabbitMQ
- **Status Queries**: Pipeline Service does not poll Job Executor Service. Status is determined by querying the database
- **CORS**: All endpoints support CORS with `Access-Control-Allow-Origin: *`

---
