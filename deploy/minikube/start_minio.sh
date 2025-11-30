#!/bin/bash
# Detect OS and install MinIO accordingly
set -e  # Exit on error

OS="$(uname -s)"
ARCH="$(uname -m)"

echo "=== MinIO Setup Script ==="
echo "Detected OS: $OS, Architecture: $ARCH"

# Check disk space before proceeding
echo "Checking disk space..."
AVAILABLE_SPACE=$(df -BG ~ | tail -1 | awk '{print $4}' | sed 's/G//')
if [ "$AVAILABLE_SPACE" -lt 1 ]; then
    echo "⚠️  Warning: Less than 1GB available space. MinIO may fail to start."
    echo "   Available: ${AVAILABLE_SPACE}GB"
    echo "   Consider cleaning up disk space first."
    read -p "Continue anyway? (y/N) " -n 1 -r
    echo
    if [[ ! $REPLY =~ ^[Yy]$ ]]; then
        exit 1
    fi
fi

# Check if MINIO is installed
if ! command -v minio &> /dev/null; then
  echo "MINIO is not installed. Installing for $OS..."
  
  case "$OS" in
    Darwin)
      # macOS - use Homebrew
      echo "Using Homebrew for macOS installation..."
      if ! command -v brew &> /dev/null; then
        echo "Error: Homebrew is required for macOS. Please install Homebrew first."
        exit 1
      fi
      brew install minio
      ;;
    Linux)
      # Linux - download binary
      echo "Using binary download for Linux installation..."
      case "$ARCH" in
        x86_64|amd64) MINIO_ARCH="amd64" ;;
        aarch64|arm64) MINIO_ARCH="arm64" ;;
        *) echo "Error: Unsupported architecture: $ARCH"; exit 1 ;;
      esac
      
      echo "Downloading MinIO for Linux ${MINIO_ARCH}..."
      if ! curl -LO "https://dl.min.io/server/minio/release/linux-${MINIO_ARCH}/minio"; then
        echo "Error: Failed to download MinIO"
        exit 1
      fi
      chmod +x minio
      sudo mv minio /usr/local/bin/
      rm -f minio  # Clean up downloaded file if still in current directory
      echo "✅ MinIO installed"
      ;;
    *)
      echo "Error: Unsupported OS: $OS"
      echo "Please install MinIO manually for your OS."
      exit 1
      ;;
  esac
else
  echo "✅ MinIO is already installed"
fi

# Check if MINIO client is installed
if ! command -v mc &> /dev/null; then
  echo "MINIO client (mc) is not installed. Installing..."
  
  case "$OS" in
    Darwin)
      # macOS - use Homebrew
      if ! command -v brew &> /dev/null; then
        echo "Error: Homebrew is required for macOS. Please install Homebrew first."
        exit 1
      fi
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
      if ! curl -LO "https://dl.min.io/client/mc/release/linux-${MC_ARCH}/mc"; then
        echo "Error: Failed to download MinIO Client"
        exit 1
      fi
      chmod +x mc
      sudo mv mc /usr/local/bin/
      rm -f mc  # Clean up downloaded file if still in current directory
      echo "✅ MinIO Client installed"
      ;;
    *)
      echo "Error: Unsupported OS: $OS"
      echo "Please install MinIO Client manually for your OS."
      exit 1
      ;;
  esac
else
  echo "✅ MinIO Client is already installed"
fi

# Create data directory with better error handling
echo "Creating MinIO data directory..."
if ! mkdir -p ~/minio-data 2>/dev/null; then
    echo "❌ Error: Failed to create ~/minio-data directory"
    echo "   This is likely due to insufficient disk space."
    echo ""
    echo "   Available space:"
    df -h ~ | tail -1
    echo ""
    echo "   Please free up disk space and try again."
    exit 1
fi
echo "✅ Data directory created"

# Check if MINIO is running
if ps aux | grep -v grep | grep -q "[m]inio server"; then
  echo "✅ MINIO is already running"
else
  echo "Starting MINIO server..."
  # Use a temporary directory if home directory is full
  if [ ! -w ~/minio-data ]; then
    echo "⚠️  Warning: Cannot write to ~/minio-data, using /tmp/minio-data instead"
    mkdir -p /tmp/minio-data
    MINIO_DATA_DIR="/tmp/minio-data"
  else
    MINIO_DATA_DIR="$HOME/minio-data"
  fi
  
  MINIO_ROOT_USER=minioadmin MINIO_ROOT_PASSWORD=minioadmin \
    minio server "$MINIO_DATA_DIR" --console-address :9001 > /tmp/minio.log 2>&1 &
  MINIO_PID=$!
  sleep 3
  
  if ! kill -0 "$MINIO_PID" 2>/dev/null; then
    echo "❌ Error: MINIO process failed to start"
    echo "   Check logs: cat /tmp/minio.log"
    exit 1
  fi
  echo "✅ MINIO server started (PID: $MINIO_PID)"
fi

# Wait for MINIO to be ready
echo "Waiting for MINIO to be ready..."
mc alias set local http://localhost:9000 minioadmin minioadmin 2>/dev/null || true
for i in $(seq 1 30); do
  if mc admin info local > /dev/null 2>&1; then
    echo "✅ MINIO is ready"
    break
  fi
  [ $((i % 5)) -eq 0 ] && echo "   Waiting... (attempt $i/30)"
  sleep 2
  if [ $i -eq 30 ]; then
    echo "❌ Error: MINIO did not become ready after 60 seconds"
    echo "   Check if MINIO is running: ps aux | grep minio"
    echo "   Check logs: cat /tmp/minio.log"
    exit 1
  fi
done

# Create bucket and set permissions
echo "Setting up cicd-logs bucket..."
mc ls local/cicd-logs > /dev/null 2>&1 || mc mb local/cicd-logs
mc anonymous set download local/cicd-logs 2>/dev/null
echo "✅ MINIO setup complete"
echo ""
echo "MinIO Console: http://localhost:9001"
echo "MinIO API: http://localhost:9000"
echo "Access Key: minioadmin"
echo "Password: minioadmin"
