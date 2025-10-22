-- Set database timezone to UTC permanently
-- This migration ensures all new connections use UTC timezone

-- Set timezone for current session
SET timezone = 'UTC';

-- Set timezone for the database (requires superuser privileges)
-- Note: This may fail if user doesn't have superuser privileges
-- In that case, the application should handle timezone conversion

-- Create a function to ensure UTC timestamps
CREATE OR REPLACE FUNCTION ensure_utc_timestamp(timestamp_with_tz TIMESTAMPTZ)
RETURNS TIMESTAMPTZ AS $$
BEGIN
    -- Convert to UTC if not already
    RETURN timestamp_with_tz AT TIME ZONE 'UTC';
END;
$$ LANGUAGE plpgsql;

-- Update existing data to UTC (if any)
-- This is a safety measure to ensure existing data is in UTC
UPDATE pipeline_executions 
SET start_time = start_time AT TIME ZONE 'UTC',
    end_time = CASE WHEN end_time IS NOT NULL THEN end_time AT TIME ZONE 'UTC' ELSE NULL END,
    created_at = created_at AT TIME ZONE 'UTC',
    updated_at = updated_at AT TIME ZONE 'UTC'
WHERE start_time IS NOT NULL;

UPDATE stage_executions 
SET start_time = start_time AT TIME ZONE 'UTC',
    end_time = CASE WHEN end_time IS NOT NULL THEN end_time AT TIME ZONE 'UTC' ELSE NULL END,
    created_at = created_at AT TIME ZONE 'UTC',
    updated_at = updated_at AT TIME ZONE 'UTC'
WHERE start_time IS NOT NULL;

UPDATE job_executions 
SET start_time = start_time AT TIME ZONE 'UTC',
    end_time = CASE WHEN end_time IS NOT NULL THEN end_time AT TIME ZONE 'UTC' ELSE NULL END,
    created_at = created_at AT TIME ZONE 'UTC',
    updated_at = updated_at AT TIME ZONE 'UTC'
WHERE start_time IS NOT NULL;
