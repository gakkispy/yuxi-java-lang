# Phase 1 Verification Checklist

Run these commands to verify Phase 1 infrastructure setup is complete.

## ✅ Step 1: Verify Project Structure

```powershell
# Check all directories exist
cd C:\Users\yjrc\Code\java\Yuxi-Know\java

# Should see 10 service directories + common + proto
Get-ChildItem -Directory

# Expected output:
# agent-service/
# auth-service/
# chat-service/
# common/
# evaluation-service/
# graph-service/
# knowledge-service/
# mindmap-service/
# proto/
# system-service/
# task-service/
# user-service/
```

## ✅ Step 2: Start Infrastructure

```powershell
# Start Nacos and databases
cd C:\Users\yjrc\Code\java\Yuxi-Know
docker compose up -d nacos postgres redis

# Wait 30 seconds for services to start
Start-Sleep -Seconds 30

# Check services are running
docker compose ps

# Expected: nacos, postgres, redis should be "Up"
```

## ✅ Step 3: Verify Nacos

```powershell
# Access Nacos console
Start-Process "http://localhost:8848/nacos"

# Login credentials:
# Username: nacos
# Password: nacos

# Check Nacos health
Invoke-WebRequest -Uri "http://localhost:8848/nacos/actuator/health" -UseBasicParsing | Select-Object -ExpandProperty Content
```

## ✅ Step 4: Verify PostgreSQL Schemas

```powershell
# Connect to PostgreSQL and list schemas
docker compose exec postgres psql -U postgres -d yuxi_know -c "\dn"

# Expected schemas:
# auth_schema
# chat_schema
# evaluation_schema
# graph_schema
# knowledge_schema
# system_schema
# task_schema
# user_schema
```

## ✅ Step 5: Build Proto Module

```powershell
cd C:\Users\yjrc\Code\java\Yuxi-Know\java

# Generate gRPC code from proto files
cd proto
mvn clean compile

# Expected: BUILD SUCCESS
# Generated files should be in target/generated-sources/
```

## ✅ Step 6: Build Common Module

```powershell
cd C:\Users\yjrc\Code\java\Yuxi-Know\java\common
mvn clean install

# Expected: BUILD SUCCESS
# JAR should be installed to local Maven repo
```

## ✅ Step 7: Build All Services

```powershell
cd C:\Users\yjrc\Code\java\Yuxi-Know\java

# Build all services (skip tests for now)
mvn clean package -DskipTests

# Expected: BUILD SUCCESS for all modules
# Time: ~2-3 minutes
```

## ✅ Step 8: Run Auth Service

```powershell
# Terminal 1: Run auth-service
cd C:\Users\yjrc\Code\java\Yuxi-Know\java\auth-service
mvn spring-boot:run

# Wait for startup (look for "Started AuthServiceApplication")
# Expected: Application starts on port 8081
# Expected: gRPC server starts on port 9001
# Expected: Registers with Nacos
```

## ✅ Step 9: Verify Service Registration

```powershell
# In a new terminal
# Check service health endpoint
Invoke-WebRequest -Uri "http://localhost:8081/actuator/health" -UseBasicParsing | Select-Object -ExpandProperty Content

# Expected JSON:
# {"status":"UP"}

# Check Nacos service list
# Go to http://localhost:8848/nacos
# Navigate to: 服务管理 -> 服务列表
# Should see: auth-service registered
```

## ✅ Step 10: Test REST API

```powershell
# Test a REST endpoint
Invoke-WebRequest -Uri "http://localhost:8081/api/auth/validate" -Headers @{"Authorization"="Bearer test"} -UseBasicParsing

# Expected: Some response (endpoint is not fully implemented yet)
```

## Verification Summary

If all steps pass, Phase 1 is successfully complete:

- ✅ Project structure created
- ✅ Maven parent POM configured
- ✅ gRPC proto definitions created
- ✅ Common utilities module built
- ✅ All 10 service scaffolds created
- ✅ Nacos running and accessible
- ✅ PostgreSQL schemas initialized
- ✅ Redis running
- ✅ Services can be built
- ✅ Services can register with Nacos

## Common Issues & Solutions

### Issue: Nacos fails to start
```powershell
# Check logs
docker compose logs nacos

# Solution: Increase memory
# Edit docker-compose.yml, increase JVM_XMX to 1024m
```

### Issue: Maven build fails with "Cannot resolve dependencies"
```powershell
# Solution: Force update
mvn clean install -U

# Or clear local Maven cache
Remove-Item -Recurse -Force "$env:USERPROFILE\.m2\repository\com\yuxi"
```

### Issue: Proto compilation fails
```powershell
# Solution: Ensure protoc is in PATH
# Maven should download it automatically

# Verify Maven sees os-maven-plugin
mvn help:effective-pom | Select-String "os.detected"
```

### Issue: Service can't connect to PostgreSQL
```powershell
# Check PostgreSQL is running
docker compose ps postgres

# Check connection
docker compose exec postgres psql -U postgres -d yuxi_know -c "SELECT version();"

# Update application-dev.yml if needed
```

### Issue: Port already in use
```powershell
# Check what's using the port
netstat -ano | findstr :8081

# Kill the process or change the port in application.yml
```

## Next Steps

Once verification is complete, proceed to:

**Phase 2: Core Services Implementation**
- Implement Auth Service (JWT, login, validation)
- Implement User Service (CRUD, departments)
- Implement System Service (configuration)
- Implement Task Service (orchestration)

See [MIGRATION_GUIDE.md](../MIGRATION_GUIDE.md) for detailed Phase 2 plan.

---

**Last Updated**: February 2, 2026
