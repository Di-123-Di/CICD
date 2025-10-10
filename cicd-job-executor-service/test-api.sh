#!/bin/bash

# Test script for Job Executor Service API
echo "Testing Job Executor Service API..."

BASE_URL="http://localhost:8082/job-executor"

# Test health endpoint
echo "1. Testing health endpoint..."
curl -s "$BASE_URL/api/jobs/health" | jq '.' || echo "Health check failed"

echo -e "\n2. Testing active jobs endpoint..."
curl -s "$BASE_URL/api/jobs/active" | jq '.' || echo "Active jobs check failed"

echo -e "\n3. Testing job execution..."
curl -X POST "$BASE_URL/api/jobs/execute" \
  -H "Content-Type: application/json" \
  -d '{
    "jobId": "test-job-1",
    "jobName": "Test Job",
    "script": ["echo", "Hello from Docker!"],
    "workingDirectory": "/workspace",
    "timeout": 30
  }' | jq '.' || echo "Job execution failed"

echo -e "\n4. Testing job status..."
sleep 2
curl -s "$BASE_URL/api/jobs/test-job-1/status" | jq '.' || echo "Job status check failed"

echo -e "\nAPI testing completed!"
