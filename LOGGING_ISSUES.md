# Logging Feature Issues

## Issue 1: [Database] Add log_location column to job_executions table

**Description:**
To support log collection and storage, we need to add a `log_location` column to the `job_executions` table. Since logs are large text files, they will be stored in MINIO (object storage) instead of the database. The database will only store the MINIO location/path where the logs are stored. These logs are the stdout and stderr output from job execution in Docker containers - including compilation output, test results, build information, error messages, etc. Logs are collected for both successful and failed jobs to help customers debug their pipelines.

**Requirements:**
- Add `log_location` column (VARCHAR(500)) to `job_executions` table to store MINIO object path
- Format: `logs/{pipelineName}/{runNo}/{stageName}/{jobName}/stdout.log` and `stderr.log` or combined path
- Create Flyway migration script `V5__Add_log_location_to_job_executions.sql`
- Update `JobExecution` entity class to include `logLocation` field with getter/setter
- Column should be nullable (for backward compatibility with existing records)

**Error handling:**
- Migration script should handle cases where column might already exist
- Entity should handle null log location values gracefully

**Expected Outputs:**
- Database migration script that adds `log_location` column
- Updated `JobExecution` entity with `logLocation` field
- Existing job executions remain functional (null log_location is acceptable)

**Size:** S

**Assigned:** @linmengl28

---

## Issue 2: [Backend] Create MINIO log storage service in job-executor-service

**Description:**
Create a service to upload job execution logs to MINIO object storage and update the database with the log location. This service will be called after job execution completes to save stdout and stderr output from Docker container execution. All logs are saved as-is without any processing or search functionality - simply store the complete log files. These logs include all output from the job script execution (compilation output, test results, error messages, etc.) and are saved for both successful and failed jobs.

**Requirements:**
- Add MINIO client dependency to `cicd-job-executor-service/pom.xml` (e.g., `io.minio:minio`)
- Create `MinioLogStorageService` in `cicd-job-executor-service`
- Service should accept `jobId`, `pipelineName`, `runNo`, `stageName`, `jobName`, `stdout`, and `stderr` parameters
- Upload stdout to MINIO: `logs/{pipelineName}/{runNo}/{stageName}/{jobName}/stdout.log` (save all content as-is)
- Upload stderr to MINIO: `logs/{pipelineName}/{runNo}/{stageName}/{jobName}/stderr.log` (save all content as-is)
- Update `job_executions` table with log_location (MINIO path prefix: `logs/{pipelineName}/{runNo}/{stageName}/{jobName}/`)
- No search functionality needed - just store the complete log files
- Handle cases where job execution record might not exist yet (log warning, don't crash)
- Include basic error handling and logging
- Configure MINIO connection via environment variables (MINIO_ENDPOINT, MINIO_ACCESS_KEY, MINIO_SECRET_KEY, MINIO_BUCKET)

**Error handling:**
- If MINIO upload fails: Log error, don't crash job execution (logs are important but shouldn't block execution)
- If job execution record doesn't exist: Log warning, return gracefully (don't throw exception)
- If database update fails: Log error with details, return error status
- Network/MINIO connection errors: Log error, don't crash the job executor

**Expected Outputs:**
- `MinioLogStorageService` class that can upload logs to MINIO
- Logs are uploaded to MINIO with proper path structure
- Database is updated with log_location for the job execution
- Service handles errors gracefully (logs error, doesn't crash job execution)

**Size:** M

**Assigned:** @Di-123-Di

---

## Issue 3: [Backend] Integrate MINIO log storage into DockerJobExecutor

**Description:**
Modify `DockerJobExecutor` to upload logs to MINIO after job execution completes. Currently, `DockerJobExecutor` collects stdout and stderr from Docker container execution (via `logContainerCmd`) but only stores them temporarily in `JobExecutionResponse`. We need to upload these logs to MINIO and update the database with the log location. Logs must be saved for both successful and failed jobs to help customers debug their pipelines - especially when jobs fail, customers need to see the error output.

**Requirements:**
- Inject `MinioLogStorageService` into `DockerJobExecutor`
- After `executeScriptInContainer` completes, call log service to upload stdout/stderr to MINIO
- Pass required parameters: `jobId`, `pipelineName`, `runNo`, `stageName`, `jobName`, `stdout`, `stderr`
- Upload logs for both successful and failed jobs
- Ensure logs are saved even if job fails
- Don't block job execution if log upload fails (log error but continue)

**Error handling:**
- If MINIO upload fails: Log error but don't fail the job execution
- If log service is unavailable: Log warning, continue with job execution
- Handle null/empty logs gracefully

**Expected Outputs:**
- All job executions have logs uploaded to MINIO
- Database is updated with log_location for each job
- Logs are saved for both successful and failed jobs
- Job execution flow is not disrupted if log saving fails

**Size:** M

**Assigned:** @Di-123-Di

---

## Issue 4: [Backend] Create API endpoint to get job log MINIO links

**Description:**
Create REST API endpoint in pipeline-service to retrieve job log MINIO links. The endpoint should return MINIO URLs/links where logs are stored, so customers can directly access and download logs from MINIO. No search functionality needed - just provide the links to the stored log files.

**Requirements:**
- Create `GET /api/pipelines/{pipelineName}/runs/{runNo}/stages/{stageName}/jobs/{jobName}/logs` endpoint
- Endpoint should query `job_executions` table to get `log_location`
- Generate MINIO URLs from log_location:
  - Format: `{MINIO_ENDPOINT}/{BUCKET}/logs/{pipelineName}/{runNo}/{stageName}/{jobName}/stdout.log`
  - Format: `{MINIO_ENDPOINT}/{BUCKET}/logs/{pipelineName}/{runNo}/{stageName}/{jobName}/stderr.log`
- Return log links in JSON format: `{"log_location": "logs/pipelineName/runNo/stageName/jobName/", "stdout_url": "http://minio:9000/bucket/logs/.../stdout.log", "stderr_url": "http://minio:9000/bucket/logs/.../stderr.log"}`
- Return 404 if job doesn't exist
- Return appropriate error messages for missing logs (job exists but no log_location found)

**Error handling:**
- Job doesn't exist: Return 404 with error message "Job not found"
- Logs don't exist (no log_location): Return 404 with error message "Logs not available for this job"
- Invalid parameters: Return 400 with validation error message
- Internal errors: Return 500 with generic error message

**Expected Outputs:**
- REST API endpoint that returns MINIO log URLs
- Returns both stdout and stderr URLs
- URLs are clickable/copyable for users to access MINIO
- Proper error handling for missing jobs/logs

**Size:** S

**Assigned:** @linmengl28

---

## Issue 5: [Backend] Update report service to include MINIO log links

**Description:**
Modify the report generation to include MINIO log links for each job in pipeline runs. The backend ReportService generates YAML reports that are displayed by the CLI report command. The reports need to show MINIO URLs where logs are stored, including start time, end time, and logs link. Since the CLI command automatically displays the YAML output from backend, updating the backend report generation will automatically make logs visible in CLI reports.

**Requirements:**
- Update backend `ReportService` in `cicd-pipeline-service` to include MINIO log links in YAML output
- Update report YAML output to include a `logs` field for each job showing MINIO URL
- Generate MINIO URLs from log_location:
  - Format: `{MINIO_ENDPOINT}/{BUCKET}/logs/{pipelineName}/{runNo}/{stageName}/{jobName}/`
  - Or show both stdout and stderr URLs separately: `stdout: http://.../stdout.log`, `stderr: http://.../stderr.log`
- Include log links in job-level, stage-level, and run-level reports
- Show start_time, end_time, and logs link together in YAML format
- Format: `logs: http://minio:9000/bucket/logs/pipelineName/runNo/stageName/jobName/`
- Only show log link if logs exist (check `job_executions.log_location` is not null)
- CLI report command will automatically display the YAML with logs (no CLI changes needed)

**Error handling:**
- If logs don't exist: Don't include logs field in YAML (or show "No logs available")
- Handle null/empty log_location gracefully
- If MINIO_ENDPOINT not configured: Show path instead of URL

**Expected Outputs:**
- Backend reports (YAML) show MINIO log URLs for jobs that have logs
- Log URL format: `logs: http://minio:9000/bucket/logs/pipelineName/runNo/stageName/jobName/`
- Reports show start_time, end_time, and logs link in YAML
- CLI report command automatically displays the logs link (no CLI code changes needed)
- Users can copy/click the link to access MINIO
- Reports without logs don't show logs field (or show "No logs available")

**Size:** S

**Assigned:** @linmengl28

---

## Issue 6: [Tests] Add unit and integration tests for logging feature

**Description:**
Add comprehensive tests for the logging feature to ensure reliability. Tests should cover MINIO log upload, database update, API endpoint, and report display.

**Requirements:**
- Unit tests for `MinioLogStorageService` (mocked MINIO client)
- Unit tests for log upload in `DockerJobExecutor` (mocked MINIO service)
- Integration tests for log location API endpoint
- Integration tests for MINIO upload and database update (with test MINIO instance or mocked)
- Tests for report command displaying log location
- Test edge cases: missing logs, MINIO connection failures, very large logs, special characters in logs

**Error handling:**
- Tests should verify error handling paths work correctly
- Tests should verify graceful degradation when MINIO upload fails
- Tests should verify database is updated correctly with log_location

**Expected Outputs:**
- All new code has test coverage
- Tests verify logs are uploaded to MINIO correctly
- Tests verify database is updated with log_location
- Tests verify log location can be retrieved correctly
- Tests handle error cases appropriately

**Size:** M

**Assigned:** @Di-123-Di

---

## Issue 7: [Documentation] Create Week 8 weekly report

**Description:**
Create weekly report for Week 8 documenting completed logging feature tasks, carry over tasks, and what worked/didn't work this week.

**Requirements:**
- Create `dev-docs/reports/weekly/week8.md`
- Document all completed logging feature issues in "Completed tasks" section
- List any carry over tasks (if any)
- Document what worked this week
- Document what did not work this week (if any)
- Follow the same format as previous weekly reports (week7.md)

**Error handling:**
- N/A (documentation task)

**Expected Outputs:**
- Weekly report file `week8.md` with all required sections
- Report follows the same format as previous weeks
- All completed issues are documented

**Size:** S

**Assigned:** @linmengl28

---

## Summary
- **Total Issues:** 7
- **Completed Issues:** 1, 4, 5 ✅
- **Pending Issues:** 2, 3, 6, 7
- **Assigned to @linmengl28:** Issues 1 ✅, 4 ✅, 5 ✅, 7
- **Assigned to @Di-123-Di:** Issues 2, 3, 6
- **Critical Path:** Issue 1 ✅ → Issue 2 → Issue 3 → Issue 4 ✅ → Issue 5 ✅ → Issue 6 → Issue 7

## Design Notes

### MINIO Storage Design
- Logs are stored in MINIO object storage (not in database)
- Database only stores log_location (MINIO path prefix)
- Path format: `logs/{pipelineName}/{runNo}/{stageName}/{jobName}/stdout.log` and `stderr.log`
- All logs are saved as-is without any processing or search functionality
- Report command displays: `start_time`, `end_time`, `logs: <MINIO_URL>`
- MINIO URL format: `http://minio:9000/bucket/logs/{pipelineName}/{runNo}/{stageName}/{jobName}/`
- Users can copy/click the MINIO link to access and download logs directly
- No search functionality - users access MINIO directly using the provided link

### MINIO Configuration
- MINIO connection configured via environment variables:
  - `MINIO_ENDPOINT`: MINIO server endpoint (e.g., `http://minio:9000`)
  - `MINIO_ACCESS_KEY`: MINIO access key
  - `MINIO_SECRET_KEY`: MINIO secret key
  - `MINIO_BUCKET`: Bucket name for storing logs (e.g., `cicd-logs`)
- MINIO should be deployed separately (not part of this feature, assume it exists)

---

## Development Guide

### Completed Issues Status

#### ✅ Issue 1: Database Migration - COMPLETED
- **Status**: ✅ Completed
- **Files Changed**:
  - `cicd-database/src/main/resources/db/migration/V5__Add_log_location_to_job_executions.sql` - Migration script
  - `cicd-database/src/main/java/com/company/cicd/database/entity/JobExecution.java` - Added `logLocation` field

**Action Required**: Execute database migration before continuing with other issues.

#### ✅ Issue 4: API Endpoint for Log Links - COMPLETED
- **Status**: ✅ Completed
- **Files Changed**:
  - `cicd-pipeline-service/src/main/java/com/company/cicd/pipeline/service/LogService.java` - Service to get log links
  - `cicd-pipeline-service/src/main/java/com/company/cicd/pipeline/controller/PipelineController.java` - Added `/api/pipelines/{pipelineName}/runs/{runNo}/stages/{stageName}/jobs/{jobName}/logs` endpoint
  - `cicd-pipeline-service/src/main/java/com/company/cicd/pipeline/dto/LogLinksResponse.java` - Response DTO with log_location, stdout_url, stderr_url

**Action Required**: Test the API endpoint (see Testing section below).

#### ✅ Issue 5: Report Service Update - COMPLETED
- **Status**: ✅ Completed
- **Files Changed**:
  - `cicd-pipeline-service/src/main/java/com/company/cicd/pipeline/service/ReportService.java` - Added log links to reports
  - `cicd-pipeline-service/src/main/resources/application.yml` - MINIO configuration (already exists)
  - `cicd-pipeline-service/src/test/java/com/company/cicd/pipeline/service/ReportServiceTest.java` - Added test cases

**Action Required**: Test the updated report functionality (see Testing section below).

### Database Migration Steps

#### Step 1: Execute Flyway Migration

Issue 1 has been completed. You need to run the database migration to add the `log_location` column:

```bash
# Navigate to project root
cd /path/to/tb-cicd

# Run Flyway migration
mvn flyway:migrate -pl cicd-database \
  -Dflyway.url=jdbc:postgresql://localhost:5432/cicd_db \
  -Dflyway.user=cicd_user \
  -Dflyway.password=cicd_password \
  -Dflyway.outOfOrder=true
```

**Note**: If you see an error about migration version ordering, use `-Dflyway.outOfOrder=true` as shown above.

#### Step 2: Verify Migration

```bash
# Connect to database and verify column exists
psql -U cicd_user -d cicd_db -c "\d job_executions"
```

You should see `log_location` column in the output:
```
log_location | character varying(500) |           |          | 
```

#### Step 3: Package the Project

After migration, package the project to ensure everything compiles:

```bash
mvn clean package -DskipTests
```

### Testing Log Links API (Issue 4)

#### Test the Log Links Endpoint

**Using curl:**
```bash
# Get log links for a specific job
curl -s http://localhost:8080/api/pipelines/test-pipeline/runs/1/stages/build/jobs/compile/logs | python3 -m json.tool
```

**Expected Response:**
```json
{
  "logLocation": "logs/test-pipeline/1/build/compile/",
  "stdoutUrl": "http://minio:9000/cicd-logs/logs/test-pipeline/1/build/compile/stdout.log",
  "stderrUrl": "http://minio:9000/cicd-logs/logs/test-pipeline/1/build/compile/stderr.log"
}
```

**Test Error Cases:**
```bash
# Job doesn't exist - should return 404
curl -s http://localhost:8080/api/pipelines/test-pipeline/runs/1/stages/build/jobs/nonexistent/logs

# Job exists but no logs - should return 404 with "Logs not available"
# (Insert a job with NULL log_location to test this)
```

### Testing Report Functionality (Issue 5)

#### Step 1: Insert Test Data

Create a SQL file `test-report-data.sql`:

```sql
-- Insert test data with log_location
DELETE FROM job_executions WHERE pipeline_name = 'test-pipeline';
DELETE FROM stage_executions WHERE pipeline_name = 'test-pipeline';
DELETE FROM pipeline_executions WHERE pipeline_name = 'test-pipeline';

-- Insert pipeline execution
INSERT INTO pipeline_executions (
    pipeline_name, run_no, status, git_repo, git_branch, git_hash, 
    start_time, end_time
) VALUES (
    'test-pipeline', 1, 'SUCCESS', 
    'https://github.com/test/repo.git', 'main', 'abc123',
    NOW() - INTERVAL '1 hour', NOW() - INTERVAL '30 minutes'
);

-- Insert stage execution
INSERT INTO stage_executions (
    pipeline_name, stage_name, status, start_time, end_time, pipeline_execution_id
) VALUES (
    'test-pipeline', 'build', 'SUCCESS',
    NOW() - INTERVAL '1 hour', NOW() - INTERVAL '45 minutes',
    (SELECT id FROM pipeline_executions WHERE pipeline_name = 'test-pipeline' AND run_no = 1)
);

-- Insert job executions with log_location
INSERT INTO job_executions (
    job_id, job_name, stage_name, pipeline_name, status,
    start_time, end_time, stage_execution_id, log_location
) VALUES 
(
    'job-1', 'compile', 'build', 'test-pipeline', 'SUCCESS',
    NOW() - INTERVAL '1 hour', NOW() - INTERVAL '50 minutes',
    (SELECT id FROM stage_executions WHERE pipeline_name = 'test-pipeline' AND stage_name = 'build'),
    'logs/test-pipeline/1/build/compile/'
),
(
    'job-2', 'test', 'build', 'test-pipeline', 'SUCCESS',
    NOW() - INTERVAL '50 minutes', NOW() - INTERVAL '45 minutes',
    (SELECT id FROM stage_executions WHERE pipeline_name = 'test-pipeline' AND stage_name = 'build'),
    'logs/test-pipeline/1/build/test/'
);
```

Execute the SQL:
```bash
psql -U cicd_user -d cicd_db -f test-report-data.sql
```

#### Step 2: Start Pipeline Service

```bash
cd cicd-pipeline-service
mvn spring-boot:run
```

Or if already packaged:
```bash
java -jar cicd-pipeline-service/target/cicd-pipeline-service-1.0.0-SNAPSHOT.jar
```

#### Step 3: Test Report API

**Using CLI:**
```bash
# Test run report (should show log links for all jobs)
./cicd report --pipeline test-pipeline --run 1

# Test stage report
./cicd report --pipeline test-pipeline --run 1 --stage build

# Test job report
./cicd report --pipeline test-pipeline --run 1 --stage build --job compile
```

**Using curl:**
```bash
# Get run report
curl -s http://localhost:8080/api/pipelines/test-pipeline/report/1 | \
  python3 -c "import sys, json; print(json.load(sys.stdin)['yaml'])"

# Get job report
curl -s http://localhost:8080/api/pipelines/test-pipeline/report/1/build/compile | \
  python3 -c "import sys, json; print(json.load(sys.stdin)['yaml'])"
```

#### Step 4: Verify Output

The report should include `logs:` field for jobs with log_location:

```yaml
pipeline:
  name: test-pipeline
  run-no: 1
  status: success
  stages:
     - name: build
       jobs:
         - name: compile
           status: success
           start: 2025-11-14T...
           end: 2025-11-14T...
           logs: http://minio:9000/cicd-logs/logs/test-pipeline/1/build/compile
```

#### Step 5: Run Unit Tests

```bash
# Run ReportService tests
mvn test -pl cicd-pipeline-service -Dtest=ReportServiceTest

# All 21 tests should pass, including:
# - testGetStageReport_WithLogLocation
# - testGetJobReport_WithLogLocation
# - testGetJobReport_WithoutLogLocation
# - testGetRunReport_WithLogLocations
```

### Next Steps for Team Members

1. **@Di-123-Di** - Continue with Issue 2 (MINIO log storage service):
   - Database migration is already done (Issue 1)
   - You can start implementing `MinioLogStorageService`
   - Use the `log_location` column that's now available in the database

2. **@linmengl28** - Issue 4 and Issue 5 are both completed:
   - Issue 4: Log links API endpoint is implemented at `/api/pipelines/{pipelineName}/runs/{runNo}/stages/{stageName}/jobs/{jobName}/logs`
   - Issue 5: Report service includes log links in YAML output
   - Both use `LogService.buildMinioUrl()` and `ReportService.buildLogLink()` for URL generation
   - You can proceed with Issue 7 (weekly report) or help with testing

### Configuration Notes

- MINIO configuration is in `cicd-pipeline-service/src/main/resources/application.yml`:
  ```yaml
  minio:
    endpoint: ${MINIO_ENDPOINT:http://minio:9000}
    bucket: ${MINIO_BUCKET:cicd-logs}
  ```

- Environment variables can override defaults:
  ```bash
  export MINIO_ENDPOINT=http://localhost:9000
  export MINIO_BUCKET=my-logs-bucket
  ```

### Troubleshooting

**Migration fails with version ordering error:**
- Use `-Dflyway.outOfOrder=true` flag as shown in migration command above

**Report doesn't show log links:**
- Verify `log_location` is set in database: `SELECT log_location FROM job_executions WHERE pipeline_name = 'test-pipeline';`
- Check MINIO configuration in `application.yml`
- Verify service is reading the correct configuration

**Tests fail:**
- Make sure `cicd-database` module is installed: `mvn install -pl cicd-database -DskipTests`
- Recompile: `mvn clean compile -pl cicd-pipeline-service -am`

