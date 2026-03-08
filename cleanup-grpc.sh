#!/bin/bash

# Bash script to clean up gRPC files
# Run this from the java/ directory

echo "===== gRPC Cleanup Script ====="

# Check if we're in the right directory
if [ ! -f "pom.xml" ]; then
    echo "Error: Please run this script from the java/ directory"
    exit 1
fi

echo -e "\nStarting gRPC cleanup..."

# 1. Remove proto module
echo -e "\n[1/3] Removing proto module..."
if [ -d "proto" ]; then
    rm -rf proto
    echo "  ✓ Removed proto/ directory"
else
    echo "  - proto/ directory not found (already removed?)"
fi

# 2. Remove grpc directories from all services
echo -e "\n[2/3] Removing gRPC service implementations..."

services=(
    "auth-service/src/main/java/com/yuxi/auth/grpc"
    "user-service/src/main/java/com/yuxi/userservice/grpc"
    "chat-service/src/main/java/com/yuxi/chatservice/grpc"
    "knowledge-service/src/main/java/com/yuxi/knowledgeservice/grpc"
    "graph-service/src/main/java/com/yuxi/graphservice/grpc"
    "system-service/src/main/java/com/yuxi/systemservice/grpc"
    "task-service/src/main/java/com/yuxi/taskservice/grpc"
    "agent-service/src/main/java/com/yuxi/agentservice/agent/grpc"
)

removed_count=0
for service_path in "${services[@]}"; do
    service_name=$(echo "$service_path" | cut -d'/' -f1)
    if [ -d "$service_path" ]; then
        rm -rf "$service_path"
        echo "  ✓ Removed gRPC files from $service_name"
        ((removed_count++))
    else
        echo "  - $service_name: gRPC files not found"
    fi
done

# 3. Verify cleanup
echo -e "\n[3/3] Verifying cleanup..."

# Check for remaining .proto files
proto_count=$(find . -name "*.proto" -type f 2>/dev/null | wc -l)
if [ "$proto_count" -eq 0 ]; then
    echo "  ✓ No .proto files found"
else
    echo "  ⚠ Warning: Found $proto_count .proto files:"
    find . -name "*.proto" -type f | sed 's/^/    - /'
fi

# Check for remaining grpc directories
grpc_count=$(find . -path "*/src/main/java/*/grpc" -type d 2>/dev/null | wc -l)
if [ "$grpc_count" -eq 0 ]; then
    echo "  ✓ No gRPC directories found"
else
    echo "  ⚠ Warning: Found $grpc_count gRPC directories:"
    find . -path "*/src/main/java/*/grpc" -type d | sed 's/^/    - /'
fi

# Summary
echo -e "\n===== Cleanup Summary ====="
echo "  • Proto module: removed"
echo "  • gRPC service files: $removed_count services cleaned"
echo -e "\n✅ gRPC cleanup completed!"

echo -e "\nNext steps:"
echo "  1. Manually update java/pom.xml to remove:"
echo "     - <module>proto</module> from <modules>"
echo "     - protobuf-maven-plugin.version property"
echo "     - proto dependency from dependencyManagement"
echo "     - protobuf-maven-plugin from pluginManagement"
echo "     - os-maven-plugin extension"
echo ""
echo "  2. Run: mvn clean install"
echo ""
echo "  3. Commit changes: git add -A && git commit -m 'chore: remove gRPC files'"

echo -e "\nSee GRPC_CLEANUP_GUIDE.md for detailed instructions."
