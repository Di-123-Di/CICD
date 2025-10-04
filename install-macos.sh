#!/bin/bash

# CI/CD Pipeline Validator macOS Installation Script
# This script installs the cicd command using Homebrew-style installation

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

# Installation directories
INSTALL_DIR="$HOME/.local/bin"
CICD_SCRIPT="$INSTALL_DIR/cicd"
PROJECT_DIR="$HOME/.local/share/cicd-validator"

print_step "Installing CI/CD Pipeline Validator for macOS..."

# Check if Java is available
if ! command -v java &> /dev/null; then
    print_error "Java is not installed or not in PATH"
    echo "Please install Java 21 or higher first:"
    echo "  brew install openjdk@21"
    echo "  echo 'export PATH=\"/opt/homebrew/opt/openjdk@21/bin:\$PATH\"' >> ~/.zshrc"
    echo "  source ~/.zshrc"
    exit 1
fi

# Check Java version
JAVA_VERSION=$(java -version 2>&1 | head -n 1 | cut -d'"' -f2 | cut -d'.' -f1)
if [ "$JAVA_VERSION" -lt 21 ]; then
    print_error "Java 21 or higher is required, found Java $JAVA_VERSION"
    echo "Please install Java 21 or higher:"
    echo "  brew install openjdk@21"
    exit 1
fi

# Create installation directories
print_step "Creating installation directories..."
mkdir -p "$INSTALL_DIR"
mkdir -p "$PROJECT_DIR"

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

# Copy project files to installation directory
print_step "Installing project files..."
cp -r "$SCRIPT_DIR"/* "$PROJECT_DIR/"

# Create the wrapper script
print_step "Creating wrapper script..."
cat > "$CICD_SCRIPT" << EOF
#!/bin/bash

# CI/CD Pipeline Validator Wrapper Script
# This script allows users to run 'cicd' command directly

# JAR file path
DEFAULT_JAR="$PROJECT_DIR/cicd-cli/target/cicd-cli-1.0.0-SNAPSHOT.jar"

# Check if JAR file exists
if [ ! -f "\$DEFAULT_JAR" ]; then
    echo "Error: JAR file not found at \$DEFAULT_JAR"
    echo "Please reinstall the tool"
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

# Add to PATH if not already there
print_step "Adding to PATH..."
if ! echo "$PATH" | grep -q "$HOME/.local/bin"; then
    echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.zshrc
    print_warning "Added $HOME/.local/bin to PATH in ~/.zshrc"
    print_warning "Please run 'source ~/.zshrc' or restart your terminal"
fi

print_success "Installation completed!"
echo ""
echo "You can now use the 'cicd' command from anywhere:"
echo "  cicd verify .pipelines/pipeline.yaml"
echo "  cicd verify .pipelines/pipeline.yaml -v"
echo "  cicd --help"
echo ""
echo "If the command is not found, run:"
echo "  source ~/.zshrc"
echo ""
echo "To uninstall, run:"
echo "  rm -rf $CICD_SCRIPT $PROJECT_DIR"
