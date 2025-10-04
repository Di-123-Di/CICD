#!/bin/bash

# CI/CD Pipeline Validator Installation Script
# This script installs the cicd command globally on the system

set -e

# Color output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

print_step() {
    echo -e "${BLUE}==> $1${NC}"
}

print_success() {
    echo -e "${GREEN}✓ $1${NC}"
}

print_error() {
    echo -e "${RED}✗ $1${NC}"
}

print_warning() {
    echo -e "${YELLOW}⚠ $1${NC}"
}

# Get the directory where this script is located
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# Installation directory
INSTALL_DIR="/usr/local/bin"
CICD_SCRIPT="$INSTALL_DIR/cicd"

print_step "Installing CI/CD Pipeline Validator..."

# Check if running as root (required for /usr/local/bin installation)
if [ "$EUID" -ne 0 ]; then
    print_error "This script must be run as root to install to $INSTALL_DIR"
    echo "Please run: sudo $0"
    exit 1
fi

# Check if Java is available
if ! command -v java &> /dev/null; then
    print_error "Java is not installed or not in PATH"
    echo "Please install Java 21 or higher first"
    exit 1
fi

# Check Java version
JAVA_VERSION=$(java -version 2>&1 | head -n 1 | cut -d'"' -f2 | cut -d'.' -f1)
if [ "$JAVA_VERSION" -lt 21 ]; then
    print_error "Java 21 or higher is required, found Java $JAVA_VERSION"
    exit 1
fi

# Build the project if needed
print_step "Building the project..."
cd "$SCRIPT_DIR"
if [ ! -f "cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar" ]; then
    print_step "JAR file not found, building project..."
    ./mvnw clean package -q
    print_success "Project built successfully"
else
    print_success "JAR file already exists"
fi

# Create the wrapper script
print_step "Creating wrapper script..."
cat > "$CICD_SCRIPT" << EOF
#!/bin/bash

# CI/CD Pipeline Validator Wrapper Script
# This script allows users to run 'cicd' command directly

# Get the directory where this script is located
SCRIPT_DIR="$(cd "$(dirname "\${BASH_SOURCE[0]}")" && pwd)"

# Default JAR file path (relative to script location)
DEFAULT_JAR="\$SCRIPT_DIR/../cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar"

# Check if JAR file exists
if [ ! -f "\$DEFAULT_JAR" ]; then
    echo "Error: JAR file not found at \$DEFAULT_JAR"
    echo "Please rebuild the project with: ./mvnw clean package"
    exit 1
fi

# Check if Java is available
if ! command -v java &> /dev/null; then
    echo "Error: Java is not installed or not in PATH"
    echo "Please install Java 21 or higher"
    exit 1
fi

# Check Java version
JAVA_VERSION=\$(java -version 2>&1 | head -n 1 | cut -d'"' -f2 | cut -d'.' -f1)
if [ "\$JAVA_VERSION" -lt 21 ]; then
    echo "Error: Java 21 or higher is required, found Java \$JAVA_VERSION"
    exit 1
fi

# Run the Java application with all passed arguments
exec java -jar "\$DEFAULT_JAR" "\$@"
EOF

# Make the script executable
chmod +x "$CICD_SCRIPT"

# Create a symlink to the project directory for the JAR file
PROJECT_LINK="/usr/local/lib/cicd-validator"
if [ -L "$PROJECT_LINK" ]; then
    rm "$PROJECT_LINK"
fi
ln -sf "$SCRIPT_DIR" "$PROJECT_LINK"

print_success "Installation completed!"
echo ""
echo "You can now use the 'cicd' command from anywhere:"
echo "  cicd verify .pipelines/pipeline.yaml"
echo "  cicd verify .pipelines/pipeline.yaml -v"
echo "  cicd --help"
echo ""
echo "To uninstall, run:"
echo "  sudo rm $CICD_SCRIPT $PROJECT_LINK"
