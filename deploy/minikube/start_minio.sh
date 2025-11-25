#!/bin/bash
# Check if MINIO is installed
if ! command -v minio &> /dev/null; then
  echo "MINIO is not installed. Installing via Homebrew..."
  brew install minio
fi

# Check if MINIO client is installed
if ! command -v mc &> /dev/null; then
  echo "MINIO client (mc) is not installed. Installing via Homebrew..."
  brew install minio/stable/mc
fi

# Create data directory
mkdir -p ~/minio-data

# Check if MINIO is running
if ps aux | grep -v grep | grep -q "minio server"; then
  echo "MINIO is already running"
else
  echo "Starting MINIO server..."
  MINIO_ROOT_USER=minioadmin MINIO_ROOT_PASSWORD=minioadmin minio server ~/minio-data --console-address :9001 > /dev/null 2>&1 &
  MINIO_PID=$!
  sleep 5
  if ! kill -0 "$MINIO_PID" 2>/dev/null; then
    echo "Warning: MINIO process may have failed to start"
  fi
fi

# Wait for MINIO to be ready
echo "Waiting for MINIO to be ready..."
mc alias set local http://localhost:9000 minioadmin minioadmin 2>/dev/null || true
for i in $(seq 1 30); do
  if mc admin info local > /dev/null 2>&1; then
    echo "MINIO is ready"
    break
  fi
  [ $((i % 5)) -eq 0 ] && echo "Waiting... (attempt $i/30)"
  sleep 2
done

# Create bucket and set permissions
echo "Setting up cicd-logs bucket..."
mc ls local/cicd-logs > /dev/null 2>&1 || mc mb local/cicd-logs
mc anonymous set download local/cicd-logs 2>/dev/null
echo "✅ MINIO setup complete"
