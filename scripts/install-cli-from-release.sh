#!/bin/bash
# Script to install CLI from GitHub Releases
# Usage: ./scripts/install-cli-from-release.sh [VERSION]
# Default: latest release

set -e

# Colors
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

VERSION="${1:-latest}"
REPO="CS7580-SEA-2025/tb-cicd"  # Update with your actual repo
INSTALL_DIR="${HOME}/.local/bin"
CLI_JAR="${INSTALL_DIR}/cicd-cli.jar"
CLI_SCRIPT="${INSTALL_DIR}/cicd"

echo -e "${GREEN}=== Installing CI/CD CLI from GitHub Releases ===${NC}"
echo ""

# Check Java
if ! command -v java &> /dev/null; then
    echo -e "${RED}❌ Java is not installed${NC}"
    echo "Please install Java 21 or higher first"
    exit 1
fi

# Check Java version
JAVA_VERSION=$(java -version 2>&1 | head -n 1 | cut -d'"' -f2 | cut -d'.' -f1)
if [ "$JAVA_VERSION" -lt 21 ]; then
    echo -e "${RED}❌ Java 21 or higher is required, found Java $JAVA_VERSION${NC}"
    exit 1
fi

# Create install directory
mkdir -p "$INSTALL_DIR"

# Download CLI
echo -e "${GREEN}Downloading CLI (version: $VERSION)...${NC}"

if [ "$VERSION" = "latest" ]; then
    # Get latest release
    LATEST_TAG=$(curl -s "https://api.github.com/repos/${REPO}/releases/latest" | grep '"tag_name":' | sed -E 's/.*"([^"]+)".*/\1/')
    if [ -z "$LATEST_TAG" ]; then
        echo -e "${RED}❌ No releases found. Please build from source using:${NC}"
        echo "  ./install-macos.sh  # macOS"
        echo "  sudo ./install.sh   # Linux"
        exit 1
    fi
    VERSION=$LATEST_TAG
    echo "Latest version: $VERSION"
fi

DOWNLOAD_URL="https://github.com/${REPO}/releases/download/${VERSION}/cicd-cli-${VERSION}.tar.gz"

echo "Downloading from: $DOWNLOAD_URL"

# Download and extract
TEMP_DIR=$(mktemp -d)
cd "$TEMP_DIR"

if curl -L "$DOWNLOAD_URL" -o cicd-cli.tar.gz 2>/dev/null; then
    tar -xzf cicd-cli.tar.gz
    mv cicd-cli.jar "$CLI_JAR"
    echo -e "${GREEN}✅ CLI downloaded${NC}"
else
    echo -e "${RED}❌ Failed to download CLI${NC}"
    echo "Please check if version $VERSION exists:"
    echo "  https://github.com/${REPO}/releases"
    echo ""
    echo "Or build from source:"
    echo "  ./install-macos.sh  # macOS"
    echo "  sudo ./install.sh   # Linux"
    exit 1
fi

# Create wrapper script
echo -e "${GREEN}Creating wrapper script...${NC}"
cat > "$CLI_SCRIPT" << EOF
#!/bin/bash
exec java -jar "$CLI_JAR" "\$@"
EOF

chmod +x "$CLI_SCRIPT"
chmod +x "$CLI_JAR"

# Add to PATH
if ! echo "$PATH" | grep -q "$HOME/.local/bin"; then
    if [ -f ~/.zshrc ]; then
        echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.zshrc
        echo -e "${YELLOW}⚠️  Added ~/.local/bin to PATH in ~/.zshrc${NC}"
        echo "Please run: source ~/.zshrc"
    elif [ -f ~/.bashrc ]; then
        echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.bashrc
        echo -e "${YELLOW}⚠️  Added ~/.local/bin to PATH in ~/.bashrc${NC}"
        echo "Please run: source ~/.bashrc"
    fi
fi

# Cleanup
cd - >/dev/null
rm -rf "$TEMP_DIR"

echo ""
echo -e "${GREEN}✅ CLI installed successfully!${NC}"
echo ""
echo "Version: $VERSION"
echo "Location: $CLI_SCRIPT"
echo ""
echo "Usage:"
echo "  cicd verify .pipelines/pipeline.yaml"
echo "  cicd run --name 'My Pipeline'"
echo ""
echo "If command not found, run:"
echo "  source ~/.zshrc  # or ~/.bashrc"

