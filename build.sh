#!/bin/bash

# ============================================================================
# Build Script for WhatsApp-Clone Chat Application
# ============================================================================

set -e  # Exit on error

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

echo -e "${GREEN}=====================================${NC}"
echo -e "${GREEN}   Building Chat Application${NC}"
echo -e "${GREEN}=====================================${NC}"

# Check Java installation
if ! command -v javac &> /dev/null; then
    echo -e "${RED}✗ Error: javac not found. Please install JDK 17 or higher${NC}"
    exit 1
fi

JAVA_VERSION=$(javac -version 2>&1 | awk '{print $2}' | cut -d'.' -f1)
if [ "$JAVA_VERSION" -lt 17 ]; then
    echo -e "${RED}✗ Error: Java 17 or higher required. Found version $JAVA_VERSION${NC}"
    exit 1
fi

echo -e "${GREEN}✓ Java version check passed${NC}"

# Create directories
echo -e "${YELLOW}Creating build directories...${NC}"
mkdir -p bin
mkdir -p logs
mkdir -p lib

# Check for required libraries
echo -e "${YELLOW}Checking dependencies...${NC}"

REQUIRED_LIBS=(
    "postgresql"
    "HikariCP"
    "jbcrypt"
    "jjwt"
)

MISSING_LIBS=0
for lib in "${REQUIRED_LIBS[@]}"; do
    if ! ls lib/*${lib}*.jar 1> /dev/null 2>&1; then
        echo -e "${RED}✗ Missing: ${lib} JAR file in lib/ directory${NC}"
        MISSING_LIBS=1
    fi
done

if [ $MISSING_LIBS -eq 1 ]; then
    echo -e "${RED}Please download the required JAR files to the lib/ directory${NC}"
    echo -e "${YELLOW}See SETUP_GUIDE.md for download links${NC}"
    exit 1
fi

echo -e "${GREEN}✓ All dependencies found${NC}"

# Clean previous build
echo -e "${YELLOW}Cleaning previous build...${NC}"
rm -rf bin/*

# Compile common classes first
echo -e "${YELLOW}Compiling common classes...${NC}"
javac -d bin -cp "lib/*" \
    src/common/model/*.java \
    src/common/protocol/*.java \
    src/common/dto/*.java 2>&1 | grep -v "Note:" || true

if [ $? -ne 0 ]; then
    echo -e "${RED}✗ Common compilation failed${NC}"
    exit 1
fi
echo -e "${GREEN}✓ Common classes compiled${NC}"

# Compile server classes
echo -e "${YELLOW}Compiling server classes...${NC}"
javac -d bin -cp "lib/*:bin" \
    src/server/config/*.java \
    src/server/security/*.java \
    src/server/dao/*.java 2>&1 | grep -v "Note:" || true

if [ $? -ne 0 ]; then
    echo -e "${RED}✗ Server compilation failed${NC}"
    exit 1
fi

# Compile server services and main
javac -d bin -cp "lib/*:bin" \
    src/server/service/*.java \
    src/server/websocket/*.java \
    src/server/*.java 2>&1 | grep -v "Note:" || true

if [ $? -ne 0 ]; then
    echo -e "${RED}✗ Server compilation failed${NC}"
    exit 1
fi
echo -e "${GREEN}✓ Server classes compiled${NC}"

# Compile client classes
echo -e "${YELLOW}Compiling client classes...${NC}"
javac -d bin -cp "lib/*:bin" \
    src/client/network/*.java \
    src/client/cache/*.java \
    src/client/service/*.java 2>&1 | grep -v "Note:" || true

if [ $? -ne 0 ]; then
    echo -e "${RED}✗ Client compilation failed${NC}"
    exit 1
fi

# Compile client UI
javac -d bin -cp "lib/*:bin" \
    src/client/ui/components/*.java \
    src/client/ui/*.java \
    src/client/*.java 2>&1 | grep -v "Note:" || true

if [ $? -ne 0 ]; then
    echo -e "${RED}✗ Client UI compilation failed${NC}"
    exit 1
fi
echo -e "${GREEN}✓ Client classes compiled${NC}"

# Copy resources
echo -e "${YELLOW}Copying resources...${NC}"
if [ -f "config.properties" ]; then
    cp config.properties bin/
    echo -e "${GREEN}✓ config.properties copied${NC}"
else
    echo -e "${YELLOW}⚠ config.properties not found, using defaults${NC}"
fi

# Create run scripts
echo -e "${YELLOW}Creating run scripts...${NC}"

# Server run script
cat > run_server.sh << 'EOF'
#!/bin/bash
echo "Starting Chat Server..."
java -Xms512m -Xmx2g -cp "bin:lib/*" server.ChatServer
EOF
chmod +x run_server.sh

# Client run script
cat > run_client.sh << 'EOF'
#!/bin/bash
echo "Starting Chat Client..."
java -Xms256m -Xmx1g -cp "bin:lib/*" client.ChatClientGUI
EOF
chmod +x run_client.sh

echo -e "${GREEN}✓ Run scripts created${NC}"

# Build summary
echo ""
echo -e "${GREEN}=====================================${NC}"
echo -e "${GREEN}   Build Completed Successfully!${NC}"
echo -e "${GREEN}=====================================${NC}"
echo ""
echo -e "To run the application:"
echo -e "  ${YELLOW}Server:${NC} ./run_server.sh"
echo -e "  ${YELLOW}Client:${NC} ./run_client.sh"
echo ""
echo -e "Or manually:"
echo -e "  ${YELLOW}Server:${NC} java -cp 'bin:lib/*' server.ChatServer"
echo -e "  ${YELLOW}Client:${NC} java -cp 'bin:lib/*' client.ChatClientGUI"
echo ""
echo -e "For help, see SETUP_GUIDE.md"
echo ""