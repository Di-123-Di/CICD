#!/bin/bash
# Script to install CLI from GitHub Releases
# Usage: ./scripts/install-cli-from-release.sh [VERSION] [GITHUB_TOKEN]
# Default: latest release
# 
# For private repositories, you need to provide a GitHub Personal Access Token:
#   ./scripts/install-cli-from-release.sh latest YOUR_GITHUB_TOKEN
# Or set it as environment variable:
#   export GITHUB_TOKEN=your_token
#   ./scripts/install-cli-from-release.sh

set -e

# Colors
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

VERSION="${1:-latest}"
GITHUB_TOKEN="${2:-${GITHUB_TOKEN}}"
REPO="CS7580-SEA-2025/tb-cicd"  # Update with your actual repo
INSTALL_DIR="${HOME}/.local/bin"
CLI_JAR="${INSTALL_DIR}/cicd-cli.jar"
CLI_SCRIPT="${INSTALL_DIR}/cicd"

# Build curl command with authentication if token is provided
CURL_CMD="curl -s"
if [ -n "$GITHUB_TOKEN" ]; then
    CURL_CMD="curl -s -H \"Authorization: token ${GITHUB_TOKEN}\""
fi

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
    echo -e "${BLUE}Fetching latest release...${NC}"
    API_RESPONSE=$(eval "$CURL_CMD" "https://api.github.com/repos/${REPO}/releases/latest")
    
    # Check for authentication errors
    if echo "$API_RESPONSE" | grep -q '"message": "Not Found"'; then
        echo -e "${RED}❌ Repository not found or access denied.${NC}"
        echo ""
        echo "This is a private repository. You need to provide a GitHub Personal Access Token:"
        echo -e "  ${GREEN}./scripts/install-cli-from-release.sh latest YOUR_GITHUB_TOKEN${NC}"
        echo ""
        echo "Or set it as environment variable:"
        echo -e "  ${GREEN}export GITHUB_TOKEN=your_token${NC}"
        echo -e "  ${GREEN}./scripts/install-cli-from-release.sh${NC}"
        echo ""
        echo "To create a token:"
        echo "  GitHub → Settings → Developer settings → Personal access tokens → Tokens (classic)"
        echo -e "  Select scope: ${YELLOW}repo${NC} (Full control of private repositories)"
        exit 1
    fi
    
    # Check for bad credentials (401)
    if echo "$API_RESPONSE" | grep -q '"message": "Bad credentials"'; then
        echo -e "${RED}❌ Authentication failed. Invalid GitHub token.${NC}"
        echo ""
        echo "Please provide a valid GitHub Personal Access Token:"
        echo -e "  ${GREEN}./scripts/install-cli-from-release.sh latest YOUR_GITHUB_TOKEN${NC}"
        exit 1
    fi
    
    LATEST_TAG=$(echo "$API_RESPONSE" | grep '"tag_name":' | sed -E 's/.*"([^"]+)".*/\1/')
    if [ -z "$LATEST_TAG" ]; then
        echo -e "${RED}❌ No releases found. Please build from source using:${NC}"
        echo "  ./scripts/install-macos.sh  # macOS"
        echo "  sudo ./scripts/install.sh   # Linux"
        exit 1
    fi
    VERSION=$LATEST_TAG
    echo "Latest version: $VERSION"
fi

# Get release assets using API (required for private repositories)
echo -e "${BLUE}Fetching release assets...${NC}"
if [ -n "$GITHUB_TOKEN" ]; then
    RELEASE_API_RESPONSE=$(curl -s -H "Authorization: token ${GITHUB_TOKEN}" "https://api.github.com/repos/${REPO}/releases/tags/${VERSION}")
else
    RELEASE_API_RESPONSE=$(curl -s "https://api.github.com/repos/${REPO}/releases/tags/${VERSION}")
fi

# Extract asset URLs from API response using Python (more reliable than grep)
# Check if Python is available
if command -v python3 &> /dev/null; then
    TAR_GZ_ASSET_URL=$(echo "$RELEASE_API_RESPONSE" | python3 -c "
import sys, json
try:
    data = json.load(sys.stdin)
    assets = [a for a in data.get('assets', []) if a.get('name', '').endswith('.tar.gz')]
    if assets:
        print(assets[0]['url'])
except:
    pass
" 2>/dev/null)
    
    ZIP_ASSET_URL=$(echo "$RELEASE_API_RESPONSE" | python3 -c "
import sys, json
try:
    data = json.load(sys.stdin)
    assets = [a for a in data.get('assets', []) if a.get('name', '').endswith('.zip')]
    if assets:
        print(assets[0]['url'])
except:
    pass
" 2>/dev/null)
else
    # Fallback to grep if Python not available (less reliable)
    TAR_GZ_ASSET_URL=$(echo "$RELEASE_API_RESPONSE" | grep -A 2 '"name": "cicd-cli-.*\.tar\.gz"' | grep '"url":' | sed -E 's/.*"url": "([^"]+)".*/\1/' | head -1)
    ZIP_ASSET_URL=$(echo "$RELEASE_API_RESPONSE" | grep -A 2 '"name": "cicd-cli-.*\.zip"' | grep '"url":' | sed -E 's/.*"url": "([^"]+)".*/\1/' | head -1)
fi

# Use API asset URLs if found (for private repos), otherwise use direct download URLs (for public repos)
if [ -n "$TAR_GZ_ASSET_URL" ]; then
    TAR_GZ_URL="$TAR_GZ_ASSET_URL"
    USE_API_TAR_GZ=true
else
    TAR_GZ_URL="https://github.com/${REPO}/releases/download/${VERSION}/cicd-cli-${VERSION}.tar.gz"
    USE_API_TAR_GZ=false
fi

if [ -n "$ZIP_ASSET_URL" ]; then
    ZIP_URL="$ZIP_ASSET_URL"
    USE_API_ZIP=true
else
    ZIP_URL="https://github.com/${REPO}/releases/download/${VERSION}/cicd-cli-${VERSION}.zip"
    USE_API_ZIP=false
fi

# Download and extract
TEMP_DIR=$(mktemp -d)
cd "$TEMP_DIR"

# Build download command with authentication if token is provided
# For API endpoints, use Accept: application/octet-stream
# For direct URLs, use standard download
if [ -n "$GITHUB_TOKEN" ]; then
    if [ "$USE_API_TAR_GZ" = "true" ]; then
        # API endpoint - needs Accept header
        DOWNLOAD_CMD="curl -L -H \"Authorization: token ${GITHUB_TOKEN}\" -H \"Accept: application/octet-stream\""
    else
        # Direct URL
        DOWNLOAD_CMD="curl -L -H \"Authorization: token ${GITHUB_TOKEN}\""
    fi
else
    DOWNLOAD_CMD="curl -L"
fi

DOWNLOAD_SUCCESS=false

# Try tar.gz first
echo "Trying to download tar.gz format..."
if eval "$DOWNLOAD_CMD" "$TAR_GZ_URL" -o cicd-cli.tar.gz 2>/dev/null; then
    # Check if file was downloaded and is not empty
    if [ -f cicd-cli.tar.gz ] && [ -s cicd-cli.tar.gz ]; then
        if tar -xzf cicd-cli.tar.gz 2>/dev/null; then
            if [ -f cicd-cli.jar ]; then
                mv cicd-cli.jar "$CLI_JAR"
                echo -e "${GREEN}✅ CLI downloaded and extracted (tar.gz)${NC}"
                DOWNLOAD_SUCCESS=true
            else
                echo -e "${YELLOW}⚠️  tar.gz extracted but cicd-cli.jar not found, trying zip format...${NC}"
                rm -f cicd-cli.tar.gz
            fi
        else
            echo -e "${YELLOW}⚠️  Failed to extract tar.gz (may be corrupted), trying zip format...${NC}"
            rm -f cicd-cli.tar.gz
        fi
    fi
fi

# If tar.gz failed, try zip
if [ "$DOWNLOAD_SUCCESS" = "false" ]; then
    echo "Trying to download zip format..."
    # Update download command for zip (check if it's API endpoint)
    if [ -n "$GITHUB_TOKEN" ]; then
        if [ "$USE_API_ZIP" = "true" ]; then
            # API endpoint - needs Accept header
            DOWNLOAD_CMD="curl -L -H \"Authorization: token ${GITHUB_TOKEN}\" -H \"Accept: application/octet-stream\""
        else
            # Direct URL
            DOWNLOAD_CMD="curl -L -H \"Authorization: token ${GITHUB_TOKEN}\""
        fi
    else
        DOWNLOAD_CMD="curl -L"
    fi
    
    if eval "$DOWNLOAD_CMD" "$ZIP_URL" -o cicd-cli.zip 2>/dev/null; then
        # Check if file was downloaded and is not empty
        if [ -f cicd-cli.zip ] && [ -s cicd-cli.zip ]; then
            if unzip -q cicd-cli.zip 2>/dev/null; then
                if [ -f cicd-cli.jar ]; then
                    mv cicd-cli.jar "$CLI_JAR"
                    echo -e "${GREEN}✅ CLI downloaded and extracted (zip)${NC}"
                    DOWNLOAD_SUCCESS=true
                else
                    echo -e "${RED}❌ zip extracted but cicd-cli.jar not found${NC}"
                fi
            else
                echo -e "${RED}❌ Failed to extract zip${NC}"
            fi
        fi
    fi
fi

# Check if download was successful
if [ "$DOWNLOAD_SUCCESS" = "false" ]; then
    echo -e "${RED}❌ Failed to download CLI from both tar.gz and zip formats${NC}"
    echo "Please check if version $VERSION exists:"
    echo "  https://github.com/${REPO}/releases"
    echo ""
    if [ -z "$GITHUB_TOKEN" ]; then
        echo -e "${YELLOW}Note: This is a private repository. You may need to provide a GitHub token:${NC}"
        echo "  ./scripts/install-cli-from-release.sh $VERSION YOUR_GITHUB_TOKEN"
    fi
    echo ""
    echo "Or build from source:"
    echo "  ./scripts/install-macos.sh  # macOS"
    echo "  sudo ./scripts/install.sh   # Linux"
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
echo "  cicd verify .pipelines/valid-pipeline.yaml"
echo "  cicd run --name 'My Pipeline'"
echo ""
echo "If command not found, run:"
echo "  source ~/.zshrc  # or ~/.bashrc"

