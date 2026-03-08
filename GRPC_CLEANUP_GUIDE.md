# gRPC Cleanup Guide

## Overview

After successfully migrating from gRPC to Apache Dubbo, these gRPC-related files and dependencies can be safely removed.

## Files to Remove

### 1. Proto Module (Entire Directory)
```
java/proto/
├── pom.xml
└── src/main/proto/
    ├── agent_service.proto
    ├── auth/auth_service.proto
    ├── chat/chat_service.proto
    ├── common/common.proto
    ├── graph/graph_service.proto
    ├── knowledge/knowledge_service.proto
    ├── system/system_service.proto
    ├── task/task_service.proto
    └── user/user_service.proto
```

**Action**: Delete entire `java/proto/` directory
```bash
rm -rf java/proto/
```

### 2. gRPC Service Implementation Files

**Auth Service**:
- `java/auth-service/src/main/java/com/yuxi/auth/grpc/AuthGrpcService.java`

**User Service**:
- `java/user-service/src/main/java/com/yuxi/userservice/grpc/UserGrpcService.java`

**Chat Service**:
- `java/chat-service/src/main/java/com/yuxi/chatservice/grpc/ChatGrpcService.java`

**Knowledge Service**:
- `java/knowledge-service/src/main/java/com/yuxi/knowledgeservice/grpc/KnowledgeGrpcService.java`

**Graph Service**:
- `java/graph-service/src/main/java/com/yuxi/graphservice/grpc/GraphGrpcService.java`

**System Service**:
- `java/system-service/src/main/java/com/yuxi/systemservice/grpc/SystemGrpcService.java`

**Task Service**:
- `java/task-service/src/main/java/com/yuxi/taskservice/grpc/TaskGrpcService.java`

**Agent Service** (special case - Python agent client):
- `java/agent-service/src/main/java/com/yuxi/agentservice/agent/grpc/PythonAgentClient.java`
- `java/agent-service/src/main/java/com/yuxi/agentservice/agent/grpc/AgentRouter.java`

**Action**: Delete all grpc directories
```bash
# Remove all grpc directories
find java/*/src/main/java -type d -name "grpc" -exec rm -rf {} +

# Or manually:
rm -rf java/auth-service/src/main/java/com/yuxi/auth/grpc/
rm -rf java/user-service/src/main/java/com/yuxi/userservice/grpc/
rm -rf java/chat-service/src/main/java/com/yuxi/chatservice/grpc/
rm -rf java/knowledge-service/src/main/java/com/yuxi/knowledgeservice/grpc/
rm -rf java/graph-service/src/main/java/com/yuxi/graphservice/grpc/
rm -rf java/system-service/src/main/java/com/yuxi/systemservice/grpc/
rm -rf java/task-service/src/main/java/com/yuxi/taskservice/grpc/
rm -rf java/agent-service/src/main/java/com/yuxi/agentservice/agent/grpc/
```

### 3. Dependencies to Remove

#### Parent POM (`java/pom.xml`)

**Remove these properties**:
```xml
<protobuf-maven-plugin.version>0.6.1</protobuf-maven-plugin.version>
```

**Remove this dependency management**:
```xml
<dependency>
    <groupId>com.yuxi</groupId>
    <artifactId>proto</artifactId>
    <version>${project.version}</version>
</dependency>
```

**Remove this plugin**:
```xml
<plugin>
    <groupId>org.xolstice.maven.plugins</groupId>
    <artifactId>protobuf-maven-plugin</artifactId>
    <version>${protobuf-maven-plugin.version}</version>
    <configuration>
        <protocArtifact>com.google.protobuf:protoc:${protobuf.version}:exe:${os.detected.classifier}</protocArtifact>
        <pluginId>grpc-java</pluginId>
        <pluginArtifact>io.grpc:protoc-gen-grpc-java:${grpc.version}:exe:${os.detected.classifier}</pluginArtifact>
    </configuration>
    <executions>
        <execution>
            <goals>
                <goal>compile</goal>
                <goal>compile-custom</goal>
            </goals>
        </execution>
    </executions>
</plugin>
```

**Remove this extension**:
```xml
<extension>
    <groupId>kr.motd.maven</groupId>
    <artifactId>os-maven-plugin</artifactId>
    <version>1.7.1</version>
</extension>
```

### 4. Module Reference

**Remove from parent POM `<modules>` section**:
```xml
<module>proto</module>
```

## Cleanup Script

### PowerShell (Windows)
```powershell
# Navigate to java directory
cd java

# Remove proto module
Remove-Item -Recurse -Force proto

# Remove grpc directories from services
$services = @(
    "auth-service",
    "user-service", 
    "chat-service",
    "knowledge-service",
    "graph-service",
    "system-service",
    "task-service",
    "agent-service"
)

foreach ($service in $services) {
    $grpcPath = "$service/src/main/java/com/yuxi/*/grpc"
    if (Test-Path $grpcPath) {
        Remove-Item -Recurse -Force $grpcPath
        Write-Host "Removed gRPC files from $service"
    }
}

Write-Host "gRPC cleanup completed!"
```

### Bash (Linux/Mac)
```bash
#!/bin/bash

# Navigate to java directory
cd java

# Remove proto module
rm -rf proto

# Remove grpc directories
find . -type d -path "*/src/main/java/*/grpc" -exec rm -rf {} + 2>/dev/null

echo "gRPC cleanup completed!"
```

## Manual Cleanup Steps

1. **Delete proto module**:
   ```bash
   cd java
   rm -rf proto/
   ```

2. **Update parent pom.xml**:
   - Remove `<module>proto</module>` from `<modules>`
   - Remove `protobuf-maven-plugin.version` property
   - Remove `proto` dependency from `<dependencyManagement>`
   - Remove `protobuf-maven-plugin` from `<pluginManagement>`
   - Remove `os-maven-plugin` extension

3. **Delete gRPC service files**:
   - Manually delete each `grpc/` directory from services

4. **Verify no imports**:
   ```bash
   # Check for any remaining gRPC imports
   grep -r "import.*grpc" java/*/src/main/java/ --include="*.java"
   grep -r "import.*proto" java/*/src/main/java/ --include="*.java"
   ```

5. **Clean and rebuild**:
   ```bash
   cd java
   mvn clean install
   ```

## Verification

After cleanup, verify:

1. **No proto files**:
   ```bash
   find java -name "*.proto"
   # Should return nothing
   ```

2. **No gRPC directories**:
   ```bash
   find java -type d -name "grpc"
   # Should return nothing
   ```

3. **Build succeeds**:
   ```bash
   cd java
   mvn clean package
   ```

4. **Services start**:
   ```bash
   # Test a service
   cd java/auth-service
   mvn spring-boot:run
   ```

## Important Notes

### ⚠️ Before Deletion

1. **Backup**: Consider creating a git branch before deletion
   ```bash
   git checkout -b backup-grpc-files
   git checkout main
   ```

2. **Review**: Check if any other code references the gRPC files
   ```bash
   grep -r "com.yuxi.*.proto" java/ --include="*.java"
   ```

3. **Test**: Ensure all Dubbo services are working

### ✅ After Deletion

1. **Update CI/CD**: Remove any gRPC-related build steps
2. **Update Documentation**: Confirm all docs reference Dubbo, not gRPC
3. **Git Commit**: 
   ```bash
   git add -A
   git commit -m "chore: remove gRPC files after Dubbo migration"
   ```

## Rollback Plan

If issues arise:

1. **Restore from backup**:
   ```bash
   git checkout backup-grpc-files -- java/proto
   ```

2. **Or restore specific files** from git history:
   ```bash
   git log -- java/proto/
   git checkout <commit-hash> -- java/proto/
   ```

## What to Keep

**DO NOT DELETE**:
- ✅ `java/yuxi-api/` - New Dubbo interface module
- ✅ `java/*/dubbo/` - Dubbo service implementations
- ✅ Dubbo dependencies in pom.xml files
- ✅ `application.yml` with Dubbo configuration
- ✅ Integration tests

## Summary

**Files to remove**: ~30+ files (entire proto module + grpc directories)
**Dependencies to remove**: 3-4 in parent pom.xml
**Estimated time**: 5-10 minutes
**Risk level**: Low (Dubbo migration complete and tested)

After cleanup, the project will be fully migrated to Apache Dubbo with no gRPC remnants.
