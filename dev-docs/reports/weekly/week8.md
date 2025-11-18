# Week 8

## Completed tasks

| Task | Weight | Assigned |
|------|--------|----------|
| [[Database] Add log_location column to job_executions table](https://github.com/CS7580-SEA-2025/tb-cicd/issues/101) | S | @linmengl28 |
| [[Backend] Create MINIO log storage service in job-executor-service](https://github.com/CS7580-SEA-2025/tb-cicd/issues/102) | M | @Di-123-Di |
| [[Backend] Integrate MINIO log storage into DockerJobExecutor](https://github.com/CS7580-SEA-2025/tb-cicd/issues/103) | M | @Di-123-Di |
| [[Backend] Create API endpoint to get job log MINIO links](https://github.com/CS7580-SEA-2025/tb-cicd/issues/104) | S | @linmengl28 |
| [[Backend] Update report service to include MINIO log links](https://github.com/CS7580-SEA-2025/tb-cicd/issues/105) | S | @linmengl28 |
| [[Tests] Add unit and integration tests for logging feature](https://github.com/CS7580-SEA-2025/tb-cicd/issues/106) | M | @Di-123-Di |
| [[Documentation] Create Week 8 weekly report](https://github.com/CS7580-SEA-2025/tb-cicd/issues/107) | S | @Di-123-Di |

## Carry over tasks

*No carry over tasks for Week 8*

## What worked this week?

1. **MINIO Log Storage Integration** – Successfully implemented MINIO-based log storage system that decouples logs from ephemeral job pods. The system stores complete stdout and stderr logs from job execution in MINIO object storage, with database storing only the log location path. This ensures logs persist even after job pods are terminated, providing users with reliable access to execution logs for debugging purposes.

2. **Comprehensive Log Access** – Implemented multiple ways for users to access logs: via CLI report command (automatically displays log links in YAML output), via REST API endpoint for programmatic access, and directly through MINIO console. The system generates full, directly accessible URLs for log files, making it easy for users to view and download logs.

3. **Graceful Error Handling** – Designed the log storage system with fail-fast logic and graceful degradation. If MINIO upload fails, the system logs the error but doesn't crash job execution, ensuring that log storage issues don't block pipeline execution. The system also handles edge cases like missing job execution records and network connection failures.

4. **Database Schema Enhancement** – Added `log_location` column to `job_executions` table with proper Flyway migration. The column stores the full MINIO URL for direct access, simplifying client-side log link generation. The migration handles backward compatibility with existing records (nullable column).

5. **SKIPPED Status Implementation** – Implemented consistent `SKIPPED` status across services for jobs that are automatically skipped when their dependencies fail. This ensures consistent reporting in both status and report commands, providing clear visibility into which jobs were skipped and why.

## What did not work this week?

1. **Local MINIO Deployment Limitations** – When deploying MINIO locally (via Homebrew), logs are still stored on the local filesystem (`~/minio-data/`). While this works for development and testing, it doesn't provide the true cloud storage benefits. For production environments, users would need to deploy MINIO in Kubernetes with persistent volumes or use cloud storage services like AWS S3.

2. **Log Storage for Skipped Jobs** – Currently, jobs that are automatically skipped due to failed dependencies don't have logs stored, which is expected behavior but could be improved. In the future, we could consider storing a brief log message indicating why the job was skipped, which would provide better visibility for users.

