# PostgreSQL Database Guide

**Quick Note**: Database is already set up during installation. This guide is for **verification** and **advanced queries**.

**Related Guides**:
- [INSTALLATION.md](INSTALLATION.md) - Database already created during installation
- [GETTING_STARTED.md](GETTING_STARTED.md) - Run your first pipeline
- [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - Solve database connection issues

## Quick Verification

Database should already exist from installation:

```bash
# Test database connection
./test-database.sh --cleanup

# Or manually verify
psql -U cicd_user -d cicd_db -c "\dt"
```

**Expected Output:**
```
                    List of relations
 Schema |         Name          | Type  |  Owner   
--------+-----------------------+-------+----------
 public | job_executions       | table | cicd_user
 public | pipeline_executions | table | cicd_user
 public | stage_executions    | table | cicd_user
```

## SQL Query Examples

Here are some useful SQL queries to explore and work with the CI/CD Pipeline database:

### Basic Data Exploration

#### 1. View All Pipeline Executions
```sql
-- Get all pipeline executions (limit to 10 for readability)
SELECT * FROM pipeline_executions LIMIT 10;

-- Get recent pipeline executions
SELECT id, pipeline_name, status, start_time, end_time, run_no 
FROM pipeline_executions 
ORDER BY created_at DESC 
LIMIT 10;
```

#### 2. View Stage Executions
```sql
-- Get all stage executions
SELECT * FROM stage_executions LIMIT 10;

-- Get stage executions for a specific pipeline
SELECT se.*, pe.pipeline_name, pe.git_hash, pe.git_branch
FROM stage_executions se
JOIN pipeline_executions pe ON se.pipeline_execution_id = pe.id
WHERE pe.pipeline_name = 'your-pipeline-name'
ORDER BY se.created_at DESC;
```

#### 3. View Job Executions
```sql
-- Get all job executions
SELECT * FROM job_executions LIMIT 10;

-- Get job executions with stage and pipeline info
SELECT je.*, se.stage_name, pe.pipeline_name, pe.git_hash
FROM job_executions je
JOIN stage_executions se ON je.stage_execution_id = se.id
JOIN pipeline_executions pe ON se.pipeline_execution_id = pe.id
ORDER BY je.created_at DESC
LIMIT 10;
```

### Status Analysis

#### 4. Pipeline Status Summary
```sql
-- Count pipelines by status
SELECT status, COUNT(*) as count
FROM pipeline_executions
GROUP BY status
ORDER BY count DESC;

-- Note: Valid status values are: PENDING, RUNNING, SUCCESS, FAILED

-- Pipeline execution trends over time
SELECT 
    DATE(created_at) as date,
    status,
    COUNT(*) as count
FROM pipeline_executions
WHERE created_at >= CURRENT_DATE - INTERVAL '7 days'
GROUP BY DATE(created_at), status
ORDER BY date DESC, status;
```

#### 5. Stage Status Analysis
```sql
-- Stage execution status summary
SELECT 
    stage_name,
    status,
    COUNT(*) as count
FROM stage_executions
GROUP BY stage_name, status
ORDER BY stage_name, status;

-- Failed stages with pipeline context
SELECT 
    pe.pipeline_name,
    se.stage_name,
    se.status,
    se.start_time,
    se.end_time
FROM stage_executions se
JOIN pipeline_executions pe ON se.pipeline_execution_id = pe.id
WHERE se.status = 'FAILED'
ORDER BY se.created_at DESC;
```

#### 6. Job Status Analysis
```sql
-- Job execution status summary
SELECT 
    job_name,
    status,
    COUNT(*) as count
FROM job_executions
GROUP BY job_name, status
ORDER BY job_name, status;

-- Longest running jobs
SELECT 
    job_id,
    job_name,
    status,
    start_time,
    end_time,
    EXTRACT(EPOCH FROM (end_time - start_time)) as duration_seconds
FROM job_executions
WHERE end_time IS NOT NULL
ORDER BY duration_seconds DESC
LIMIT 10;
```

### Performance and Monitoring

#### 7. Execution Time Analysis
```sql
-- Average execution times by pipeline
SELECT 
    pipeline_name,
    COUNT(*) as total_runs,
    AVG(EXTRACT(EPOCH FROM (end_time - start_time))) as avg_duration_seconds,
    MIN(EXTRACT(EPOCH FROM (end_time - start_time))) as min_duration_seconds,
    MAX(EXTRACT(EPOCH FROM (end_time - start_time))) as max_duration_seconds
FROM pipeline_executions
WHERE end_time IS NOT NULL
GROUP BY pipeline_name
ORDER BY avg_duration_seconds DESC;

-- Recent execution performance
SELECT 
    pipeline_name,
    run_no,
    status,
    start_time,
    end_time,
    EXTRACT(EPOCH FROM (end_time - start_time)) as duration_seconds
FROM pipeline_executions
WHERE created_at >= CURRENT_DATE - INTERVAL '1 day'
ORDER BY created_at DESC;
```

#### 8. Error Analysis
```sql
-- Failed executions with details
SELECT 
    pe.pipeline_name,
    pe.run_no,
    pe.status as pipeline_status,
    se.stage_name,
    se.status as stage_status,
    je.job_name,
    je.status as job_status,
    pe.created_at
FROM pipeline_executions pe
LEFT JOIN stage_executions se ON pe.id = se.pipeline_execution_id
LEFT JOIN job_executions je ON se.id = je.stage_execution_id
WHERE pe.status = 'FAILED' OR se.status = 'FAILED' OR je.status = 'FAILED'
ORDER BY pe.created_at DESC
LIMIT 20;
```

### Data Management

#### 9. Cleanup Queries
```sql
-- Delete old completed executions (older than 30 days)
DELETE FROM job_executions 
WHERE stage_execution_id IN (
    SELECT se.id FROM stage_executions se
    JOIN pipeline_executions pe ON se.pipeline_execution_id = pe.id
    WHERE pe.status IN ('SUCCESS', 'FAILED') 
    AND pe.created_at < CURRENT_DATE - INTERVAL '30 days'
);

-- Count records before cleanup
SELECT 
    'pipeline_executions' as table_name,
    COUNT(*) as count
FROM pipeline_executions
UNION ALL
SELECT 
    'stage_executions' as table_name,
    COUNT(*) as count
FROM stage_executions
UNION ALL
SELECT 
    'job_executions' as table_name,
    COUNT(*) as count
FROM job_executions;
```

#### 10. Database Health Check
```sql
-- Check database health and statistics
SELECT 
    schemaname,
    tablename,
    n_tup_ins as inserts,
    n_tup_upd as updates,
    n_tup_del as deletes,
    n_live_tup as live_tuples,
    n_dead_tup as dead_tuples
FROM pg_stat_user_tables
WHERE schemaname = 'public'
ORDER BY tablename;

-- Check table sizes
SELECT 
    tablename,
    pg_size_pretty(pg_total_relation_size(schemaname||'.'||tablename)) as size
FROM pg_tables
WHERE schemaname = 'public'
ORDER BY pg_total_relation_size(schemaname||'.'||tablename) DESC;
```

### Advanced Queries

#### 11. Complete Execution Chain
```sql
-- Get complete execution chain for a specific pipeline run
SELECT 
    pe.pipeline_name,
    pe.run_no,
    pe.status as pipeline_status,
    se.stage_name,
    se.status as stage_status,
    je.job_name,
    je.job_id,
    je.status as job_status,
    je.start_time as job_start,
    je.end_time as job_end
FROM pipeline_executions pe
LEFT JOIN stage_executions se ON pe.id = se.pipeline_execution_id
LEFT JOIN job_executions je ON se.id = je.stage_execution_id
WHERE pe.pipeline_name = 'your-pipeline-name'
AND pe.run_no = 1
ORDER BY se.created_at, je.created_at;
```

#### 12. Git Information Analysis
```sql
-- Analyze by Git branch
SELECT 
    git_branch,
    COUNT(*) as pipeline_count,
    COUNT(CASE WHEN status = 'SUCCESS' THEN 1 END) as success_count,
    COUNT(CASE WHEN status = 'FAILED' THEN 1 END) as failed_count,
    ROUND(COUNT(CASE WHEN status = 'SUCCESS' THEN 1 END) * 100.0 / COUNT(*), 2) as success_rate
FROM pipeline_executions
GROUP BY git_branch
ORDER BY pipeline_count DESC;

-- Recent Git commits
SELECT 
    git_hash,
    git_branch,
    pipeline_name,
    status,
    created_at
FROM pipeline_executions
WHERE created_at >= CURRENT_DATE - INTERVAL '7 days'
ORDER BY created_at DESC
LIMIT 20;
```

### Quick Reference Commands

```sql
-- Connect to database
psql -U cicd_user -d cicd_db

-- List all tables
\dt

-- Describe table structure
\d pipeline_executions
\d stage_executions
\d job_executions

-- Show table indexes
\di

-- Show table constraints
\d+ pipeline_executions

-- Exit psql
\q
```


## Troubleshooting

If you encounter database issues, see [TROUBLESHOOTING.md](TROUBLESHOOTING.md#2-database-connection-issues).

## Next Steps

1. [GETTING_STARTED.md](GETTING_STARTED.md) - Run your first pipeline
2. [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - If you encounter issues
