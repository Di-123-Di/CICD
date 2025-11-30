#!/bin/bash
# Detect OS and install MinIO accordingly
OS="$(uname -s)"
ARCH="$(uname -m)"

# Check if MINIO is installed
if ! command -v minio &> /dev/null; then
  echo "MINIO is not installed. Installing..."
  
  case "$OS" in
    Darwin)
      # macOS - use Homebrew
      if ! command -v brew &> /dev/null; then
        echo "Error: Homebrew is required for macOS. Please install Homebrew first."
        exit 1
      fi
      brew install minio
      ;;
    Linux)
      # Linux - download binary
      case "$ARCH" in
        x86_64|amd64) MINIO_ARCH="amd64" ;;
        aarch64|arm64) MINIO_ARCH="arm64" ;;
        *) echo "Error: Unsupported architecture: $ARCH"; exit 1 ;;
      esac
      
      echo "Downloading MinIO for Linux ${MINIO_ARCH}..."
      curl -LO "https://dl.min.io/server/minio/release/linux-${MINIO_ARCH}/minio"
      chmod +x minio
      sudo mv minio /usr/local/bin/
      rm -f minio  # Clean up downloaded file if still in current directory
      echo "✅ MinIO installed"
      ;;
    *)
      echo "Error: Unsupported OS: $OS"
      exit 1
      ;;
  esac
fi

# Check if MINIO client is installed
if ! command -v mc &> /dev/null; then
  echo "MINIO client (mc) is not installed. Installing..."
  
  case "$OS" in
    Darwin)
      # macOS - use Homebrew
      brew install minio/stable/mc
      ;;
    Linux)
      # Linux - download binary
      case "$ARCH" in
        x86_64|amd64) MC_ARCH="amd64" ;;
        aarch64|arm64) MC_ARCH="arm64" ;;
        *) echo "Error: Unsupported architecture: $ARCH"; exit 1 ;;
      esac
      
      echo "Downloading MinIO Client for Linux ${MC_ARCH}..."
      curl -LO "https://dl.min.io/client/mc/release/linux-${MC_ARCH}/mc"
      chmod +x mc
      sudo mv mc /usr/local/bin/
      rm -f mc  # Clean up downloaded file if still in current directory
      echo "✅ MinIO Client installed"
      ;;
    *)
      echo "Error: Unsupported OS: $OS"
      exit 1
      ;;
  esac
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
