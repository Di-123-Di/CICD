#!/bin/bash

# =====================================================
# CI/CD Pipeline Database Test Script
# =====================================================
# This script tests the database connection and functionality
# =====================================================

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Default values
DB_NAME="cicd_db"
DB_USER="cicd_user"
DB_HOST="localhost"
DB_PORT="5432"

# Global test pipeline name
TEST_PIPELINE_NAME=""

# Function to print colored output
print_status() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

print_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# Function to test database connection
test_connection() {
    print_status "Testing database connection..."
    
    # Try to find psql in common locations
    PSQL_PATH=""
    if command -v psql &> /dev/null; then
        PSQL_PATH="psql"
    elif [ -f "/opt/homebrew/Cellar/postgresql@15/15.14/bin/psql" ]; then
        PSQL_PATH="/opt/homebrew/Cellar/postgresql@15/15.14/bin/psql"
    elif [ -f "/opt/homebrew/bin/psql" ]; then
        PSQL_PATH="/opt/homebrew/bin/psql"
    fi
    
    if [ -n "$PSQL_PATH" ]; then
        if PGPASSWORD=cicd_password $PSQL_PATH -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -c '\q' 2>/dev/null; then
            print_success "Database connection successful"
            export PSQL_CMD="$PSQL_PATH"
            return 0
        else
            print_error "Database connection failed"
            return 1
        fi
    else
        print_error "PostgreSQL client (psql) not found"
        return 1
    fi
}

# Function to test table existence
test_tables() {
    print_status "Testing table existence..."
    
    TABLES=("pipeline_executions" "stage_executions" "job_executions")
    
    for table in "${TABLES[@]}"; do
        if PGPASSWORD=cicd_password $PSQL_CMD -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -c "SELECT 1 FROM $table LIMIT 1;" >/dev/null 2>&1; then
            print_success "Table $table exists and is accessible"
        else
            print_error "Table $table does not exist or is not accessible"
            return 1
        fi
    done
}

# Function to test data insertion
test_data_insertion() {
    print_status "Testing data insertion..."
    
    # Generate unique test pipeline name to avoid conflicts
    TEST_PIPELINE_NAME="test-pipeline-$(date +%s)"
    export TEST_PIPELINE_NAME
    
    # Insert test pipeline execution
    PIPELINE_ID=$(PGPASSWORD=cicd_password $PSQL_CMD -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -t -A -c "
        INSERT INTO pipeline_executions (pipeline_name, start_time, status, run_no)
        VALUES ('$TEST_PIPELINE_NAME', NOW() AT TIME ZONE 'UTC', 'PENDING', 1)
        RETURNING id;
    " | head -1)
    
    if [ -n "$PIPELINE_ID" ] && [ "$PIPELINE_ID" -gt 0 ] 2>/dev/null; then
        print_success "Pipeline execution inserted with ID: $PIPELINE_ID"
    else
        print_error "Failed to insert pipeline execution"
        return 1
    fi
    
    # Insert test stage execution
    STAGE_ID=$(PGPASSWORD=cicd_password $PSQL_CMD -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -t -A -c "
        INSERT INTO stage_executions (pipeline_name, stage_name, start_time, status, pipeline_execution_id)
        VALUES ('$TEST_PIPELINE_NAME', 'test-stage', NOW() AT TIME ZONE 'UTC', 'PENDING', $PIPELINE_ID)
        RETURNING id;
    " | head -1)
    
    if [ -n "$STAGE_ID" ] && [ "$STAGE_ID" -gt 0 ] 2>/dev/null; then
        print_success "Stage execution inserted with ID: $STAGE_ID"
    else
        print_error "Failed to insert stage execution"
        return 1
    fi
    
    # Insert test job execution
    JOB_ID=$(PGPASSWORD=cicd_password $PSQL_CMD -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -t -A -c "
        INSERT INTO job_executions (job_id, job_name, stage_name, pipeline_name, start_time, status, stage_execution_id)
        VALUES ('test-job-$(date +%s)', 'test-job', 'test-stage', '$TEST_PIPELINE_NAME', NOW() AT TIME ZONE 'UTC', 'PENDING', $STAGE_ID)
        RETURNING id;
    " | head -1)
    
    if [ -n "$JOB_ID" ] && [ "$JOB_ID" -gt 0 ] 2>/dev/null; then
        print_success "Job execution inserted with ID: $JOB_ID"
    else
        print_error "Failed to insert job execution"
        return 1
    fi
}

# Function to test data retrieval
test_data_retrieval() {
    print_status "Testing data retrieval..."
    
    # Test pipeline execution retrieval
    PIPELINE_COUNT=$(PGPASSWORD=cicd_password $PSQL_CMD -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -t -A -c "SELECT COUNT(*) FROM pipeline_executions WHERE pipeline_name = '$TEST_PIPELINE_NAME';" | head -1)
    
    if [ "$PIPELINE_COUNT" -gt 0 ]; then
        print_success "Pipeline execution retrieval successful ($PIPELINE_COUNT records found)"
    else
        print_error "Failed to retrieve pipeline executions"
        return 1
    fi
    
    # Test stage execution retrieval
    STAGE_COUNT=$(PGPASSWORD=cicd_password $PSQL_CMD -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -t -A -c "SELECT COUNT(*) FROM stage_executions WHERE pipeline_name = '$TEST_PIPELINE_NAME';" | head -1)
    
    if [ "$STAGE_COUNT" -gt 0 ]; then
        print_success "Stage execution retrieval successful ($STAGE_COUNT records found)"
    else
        print_error "Failed to retrieve stage executions"
        return 1
    fi
    
    # Test job execution retrieval
    JOB_COUNT=$(PGPASSWORD=cicd_password $PSQL_CMD -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -t -A -c "SELECT COUNT(*) FROM job_executions WHERE pipeline_name = '$TEST_PIPELINE_NAME';" | head -1)
    
    if [ "$JOB_COUNT" -gt 0 ]; then
        print_success "Job execution retrieval successful ($JOB_COUNT records found)"
    else
        print_error "Failed to retrieve job executions"
        return 1
    fi
}

# Function to test status updates
test_status_updates() {
    print_status "Testing status updates..."
    
    # Update pipeline status
    PGPASSWORD=cicd_password $PSQL_CMD -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -c "
        UPDATE pipeline_executions 
        SET status = 'SUCCESS', end_time = NOW() AT TIME ZONE 'UTC' 
        WHERE pipeline_name = '$TEST_PIPELINE_NAME';
    " >/dev/null 2>&1
    
    if [ $? -eq 0 ]; then
        print_success "Pipeline status update successful"
    else
        print_error "Failed to update pipeline status"
        return 1
    fi
    
    # Update stage status
    PGPASSWORD=cicd_password $PSQL_CMD -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -c "
        UPDATE stage_executions 
        SET status = 'SUCCESS', end_time = NOW() AT TIME ZONE 'UTC' 
        WHERE pipeline_name = '$TEST_PIPELINE_NAME';
    " >/dev/null 2>&1
    
    if [ $? -eq 0 ]; then
        print_success "Stage status update successful"
    else
        print_error "Failed to update stage status"
        return 1
    fi
    
    # Update job status
    PGPASSWORD=cicd_password $PSQL_CMD -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -c "
        UPDATE job_executions 
        SET status = 'SUCCESS', end_time = NOW() AT TIME ZONE 'UTC' 
        WHERE pipeline_name = '$TEST_PIPELINE_NAME';
    " >/dev/null 2>&1
    
    if [ $? -eq 0 ]; then
        print_success "Job status update successful"
    else
        print_error "Failed to update job status"
        return 1
    fi
}

# Function to cleanup test data
cleanup_test_data() {
    print_status "Cleaning up test data..."
    
    if [ -n "$TEST_PIPELINE_NAME" ]; then
        $PSQL_CMD -U $DB_USER -h $DB_HOST -p $DB_PORT -d $DB_NAME -c "
            DELETE FROM job_executions WHERE pipeline_name = '$TEST_PIPELINE_NAME';
            DELETE FROM stage_executions WHERE pipeline_name = '$TEST_PIPELINE_NAME';
            DELETE FROM pipeline_executions WHERE pipeline_name = '$TEST_PIPELINE_NAME';
        " >/dev/null 2>&1
    fi
    
    print_success "Test data cleaned up"
}

# Function to show help
show_help() {
    echo "CI/CD Pipeline Database Test Script"
    echo
    echo "Usage: $0 [OPTIONS]"
    echo
    echo "Options:"
    echo "  -h, --host HOST        Database host (default: localhost)"
    echo "  -p, --port PORT        Database port (default: 5432)"
    echo "  -d, --database NAME    Database name (default: cicd_db)"
    echo "  -u, --user USER        Database user (default: cicd_user)"
    echo "  --cleanup              Clean up test data after testing"
    echo "  --help                 Show this help message"
    echo
    echo "Examples:"
    echo "  $0                     # Test with default settings"
    echo "  $0 --cleanup           # Test and clean up afterwards"
    echo "  $0 -h localhost -p 5432 # Test with custom host and port"
    echo
}

# Parse command line arguments
CLEANUP=false

while [[ $# -gt 0 ]]; do
    case $1 in
        -h|--host)
            DB_HOST="$2"
            shift 2
            ;;
        -p|--port)
            DB_PORT="$2"
            shift 2
            ;;
        -d|--database)
            DB_NAME="$2"
            shift 2
            ;;
        -u|--user)
            DB_USER="$2"
            shift 2
            ;;
        --cleanup)
            CLEANUP=true
            shift
            ;;
        --help)
            show_help
            exit 0
            ;;
        *)
            print_error "Unknown option: $1"
            show_help
            exit 1
            ;;
    esac
done

# Main execution
main() {
    echo "====================================================="
    echo "CI/CD Pipeline Database Test"
    echo "====================================================="
    echo
    
    # Test connection
    if ! test_connection; then
        exit 1
    fi
    
    # Test tables
    if ! test_tables; then
        exit 1
    fi
    
    # Test data insertion
    if ! test_data_insertion; then
        exit 1
    fi
    
    # Test data retrieval
    if ! test_data_retrieval; then
        exit 1
    fi
    
    # Test status updates
    if ! test_status_updates; then
        exit 1
    fi
    
    # Cleanup if requested
    if [ "$CLEANUP" = true ]; then
        cleanup_test_data
    fi
    
    print_success "All database tests passed successfully!"
    echo
    echo "Database is ready for use with the CI/CD Pipeline system."
}

# Run main function
main "$@"
