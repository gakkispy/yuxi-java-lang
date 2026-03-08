# Yuxi-Know Microservices - Dubbo Migration

## 🎯 Overview

This project has been migrated from gRPC to **Apache Dubbo** for inter-service communication. This document provides a comprehensive guide for developers working on the Java microservices.

## 📂 Project Structure

```
java/
├── common/              # Shared utilities and common code
├── yuxi-api/            # Dubbo service interfaces and DTOs (replaces proto/)
│   └── src/main/java/com/yuxi/api/
│       ├── common/      # Common DTOs (Status, Pagination, etc.)
│       ├── auth/        # AuthService interface and DTOs
│       ├── user/        # UserService interface and DTOs
│       ├── chat/        # ChatService interface and DTOs
│       ├── knowledge/   # KnowledgeService interface and DTOs
│       ├── graph/       # GraphService interface and DTOs
│       ├── system/      # SystemService interface and DTOs
│       └── task/        # TaskService interface and DTOs
├── auth-service/        # Authentication service
├── user-service/        # User management service
├── chat-service/        # Chat service
├── knowledge-service/   # Knowledge base service
├── graph-service/       # Knowledge graph service
├── system-service/      # System configuration service
├── task-service/        # Background task service
└── agent-service/       # AI agent service
```

## 🚀 Key Changes from gRPC to Dubbo

### 1. Service Definition

**Before (gRPC with .proto files):**
```protobuf
syntax = "proto3";

service AuthService {
  rpc Login(LoginRequest) returns (LoginResponse);
}

message LoginRequest {
  string username = 1;
  string password = 2;
}
```

**After (Dubbo with Java interfaces):**
```java
public interface AuthService {
    LoginResponse login(LoginRequest request);
}

@Data
public class LoginRequest implements Serializable {
    private String username;
    private String password;
}
```

### 2. Service Implementation

**Before (gRPC):**
```java
@GrpcService
public class AuthGrpcService extends AuthServiceGrpc.AuthServiceImplBase {
    @Override
    public void login(LoginRequest request, StreamObserver<LoginResponse> responseObserver) {
        // Implementation
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }
}
```

**After (Dubbo):**
```java
@DubboService(version = "1.0.0", group = "yuxi-know", timeout = 5000)
@Component
public class AuthDubboServiceImpl implements AuthService {
    @Override
    public LoginResponse login(LoginRequest request) {
        // Implementation
        return response;
    }
}
```

### 3. Service Consumer

**Before (gRPC):**
```java
@GrpcClient("auth-service")
private AuthServiceGrpc.AuthServiceBlockingStub authServiceStub;

public void validateToken(String token) {
    TokenRequest request = TokenRequest.newBuilder()
        .setToken(token)
        .build();
    ValidationResponse response = authServiceStub.validateToken(request);
}
```

**After (Dubbo):**
```java
@DubboReference(version = "1.0.0", group = "yuxi-know", check = false)
private AuthService authService;

public void validateToken(String token) {
    TokenRequest request = new TokenRequest();
    request.setToken(token);
    ValidationResponse response = authService.validateToken(request);
}
```

### 4. Configuration

**Before (application.yml with gRPC):**
```yaml
grpc:
  server:
    port: 9001
  client:
    auth-service:
      address: discovery:///auth-service
```

**After (application.yml with Dubbo):**
```yaml
dubbo:
  application:
    name: auth-service
  protocol:
    name: dubbo
    port: 20881
  registry:
    address: nacos://localhost:8848
    parameters:
      namespace: dev
      group: yuxi-know
  provider:
    timeout: 5000
    retries: 0
    version: 1.0.0
    group: yuxi-know
  scan:
    base-packages: com.yuxi.auth
```

## 🛠️ Development Guide

### Adding a New Service Interface

1. **Create interface in yuxi-api module:**

```java
package com.yuxi.api.myservice;

import com.yuxi.api.myservice.dto.*;

public interface MyService {
    MyResponse doSomething(MyRequest request);
}
```

2. **Create DTOs:**

```java
package com.yuxi.api.myservice.dto;

import lombok.Data;
import java.io.Serializable;

@Data
public class MyRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    private String data;
}

@Data
public class MyResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    private String result;
    private Status status;
}
```

3. **Implement service provider:**

```java
package com.yuxi.myservice.dubbo;

import com.yuxi.api.myservice.MyService;
import org.apache.dubbo.config.annotation.DubboService;

@DubboService(version = "1.0.0", group = "yuxi-know")
@Component
public class MyServiceImpl implements MyService {
    @Override
    public MyResponse doSomething(MyRequest request) {
        // Implementation
        return response;
    }
}
```

4. **Consume service:**

```java
@DubboReference(version = "1.0.0", group = "yuxi-know", check = false)
private MyService myService;
```

### Service Ports

| Service | HTTP Port | Dubbo Port |
|---------|-----------|------------|
| auth-service | 8081 | 20881 |
| user-service | 8082 | 20882 |
| chat-service | 8083 | 20883 |
| knowledge-service | 8084 | 20884 |
| graph-service | 8085 | 20885 |
| system-service | 8086 | 20886 |
| task-service | 8087 | 20887 |
| agent-service | 8088 | 20888 |

## 📦 Building the Project

### Build all modules:
```bash
cd java
mvn clean install
```

### Build specific service:
```bash
cd java/auth-service
mvn clean package
```

### Skip tests:
```bash
mvn clean install -DskipTests
```

## 🐳 Running with Docker

### Build and start all services:
```bash
docker-compose up -d
```

### View logs:
```bash
docker-compose logs -f auth-service
```

## 🧪 Testing

### Unit Tests
```bash
mvn test
```

### Integration Tests
```bash
mvn verify
```

### Dubbo Service Testing

Use Dubbo Admin or generic invocation for testing:

```java
@SpringBootTest
@DubboTest
class AuthServiceTest {
    
    @DubboReference
    private AuthService authService;
    
    @Test
    void testLogin() {
        LoginRequest request = new LoginRequest();
        request.setUsername("admin");
        request.setPassword("password");
        
        LoginResponse response = authService.login(request);
        
        assertNotNull(response.getAccessToken());
    }
}
```

## 🔍 Troubleshooting

### Common Issues

1. **Service not registered in Nacos**
   - Check Nacos console: http://localhost:8848/nacos
   - Verify `dubbo.registry.address` is correct
   - Ensure Nacos is running

2. **Dubbo invocation timeout**
   - Increase timeout: `@DubboReference(timeout = 10000)`
   - Check if provider service is running
   - Review logs for errors

3. **Serialization errors**
   - Ensure all DTOs implement `Serializable`
   - Add `serialVersionUID` to DTOs
   - Check Dubbo serialization configuration

4. **Version/Group mismatch**
   - Ensure consumer and provider have same version
   - Verify group name matches: `group = "yuxi-know"`

## 📚 Additional Resources

- [Apache Dubbo Documentation](https://dubbo.apache.org/en/docs/)
- [Dubbo Spring Boot Starter](https://github.com/apache/dubbo-spring-boot-project)
- [Nacos Documentation](https://nacos.io/en-us/docs/what-is-nacos.html)
- [Migration Guide](../MIGRATION_GUIDE.md)
- [Dubbo Migration Notes](../docs/vibe/DUBBO_MIGRATION_NOTES.md)

## ⚡ Performance Tips

1. **Use connection pooling**: Dubbo provides built-in connection pooling
2. **Enable compression**: For large payloads
   ```yaml
   dubbo:
     protocol:
       serialization: hessian2
       codec: dubbo
   ```
3. **Async invocation** for non-blocking calls:
   ```java
   CompletableFuture<Response> future = RpcContext.getContext()
       .asyncCall(() -> service.method(request));
   ```

## 🎓 Best Practices

1. **Always implement Serializable** for DTOs
2. **Use meaningful versions** for API evolution
3. **Set appropriate timeouts** based on operation complexity
4. **Handle exceptions** gracefully in service implementations
5. **Use @DubboReference(check = false)** in development to prevent startup failures
6. **Enable Dubbo QoS** for runtime monitoring and management

## 📝 Migration Checklist

- [x] Parent POM updated with Dubbo dependencies
- [x] Created yuxi-api module with service interfaces
- [x] Auth service migrated to Dubbo
- [ ] User service migration
- [ ] Chat service migration
- [ ] Knowledge service migration
- [ ] Graph service migration
- [ ] System service migration
- [ ] Task service migration
- [ ] Agent service migration
- [ ] Integration tests updated
- [ ] Documentation completed

## 🤝 Contributing

When adding new features:
1. Define interface in `yuxi-api` module
2. Create DTOs with proper serialization
3. Implement service with `@DubboService`
4. Add unit and integration tests
5. Update this README if needed

## 📧 Contact

For questions or issues, please contact the development team or create an issue in the repository.
