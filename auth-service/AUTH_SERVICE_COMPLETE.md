# Auth Service Implementation Complete ✅

## Overview
Auth Service is the first microservice implemented in Phase 2, providing JWT-based authentication and user management.

## Architecture
- **HTTP REST API**: Port 8081 - For frontend compatibility
- **gRPC API**: Port 9001 - For inter-service communication
- **Database**: PostgreSQL (auth_schema)
- **Cache**: Redis (token blacklist)

## Components Implemented

### 1. Entities
- `User.java` - JPA entity with full user profile fields

### 2. Repositories
- `UserRepository.java` - Spring Data JPA with custom queries (findByUsername, findByPhoneNumber)

### 3. Services
- **JwtTokenService.java**
  - JWT token generation (access + refresh tokens)
  - Token validation with claims extraction
  - HS256 signing algorithm
  - Configurable expiration times
  
- **TokenBlacklistService.java**
  - Redis-based token blacklist
  - TTL management for automatic cleanup
  - Blacklist check before validation
  
- **AuthService.java**
  - Login (username/phone lookup, BCrypt password verification)
  - Logout (add token to blacklist)
  - Token validation (check blacklist + DB + active status)
  - Token refresh (generate new access token)
  - Initialize super admin (first-time setup)

### 4. Controllers
- **REST API** (`AuthController.java`)
  - POST `/api/auth/token` - Login
  - POST `/api/auth/logout` - Logout
  - GET `/api/auth/validate` - Validate token
  - POST `/api/auth/refresh` - Refresh access token
  - POST `/api/auth/initialize-admin` - Initialize super admin

- **gRPC API** (`AuthGrpcService.java`)
  - `Login` - Authentication
  - `ValidateToken` - Token validation for other services
  - `RefreshToken` - Token refresh
  - `Logout` - User logout
  - `InitializeSuperAdmin` - Admin initialization

### 5. DTOs
- `LoginRequest.java` - Login credentials with validation
- `LoginResponse.java` - JWT tokens + user info
- `InitAdminRequest.java` - Admin initialization with validation
- `TokenValidationResponse.java` - Validation result

### 6. Configuration
- **JwtConfig.java** - JWT properties (secret, expiration, issuer)
- **SecurityConfig.java** - BCrypt password encoder bean
- **RedisConfig.java** - StringRedisTemplate for token blacklist
- **GlobalExceptionHandler.java** - Centralized exception handling

## Features

### Security
- ✅ BCrypt password hashing
- ✅ JWT token-based authentication
- ✅ Dual token system (access + refresh)
- ✅ Token blacklist for logout
- ✅ Token expiration validation
- ✅ User active status check

### Functionality
- ✅ Username/phone number login
- ✅ Super admin initialization
- ✅ Token refresh without re-login
- ✅ Secure logout with blacklist
- ✅ Multi-protocol support (REST + gRPC)

### Error Handling
- ✅ Business exception handling
- ✅ JWT exception handling
- ✅ Validation error handling
- ✅ Standardized error responses

## Configuration

### Application Properties (application.yml)
```yaml
spring:
  application:
    name: auth-service
  datasource:
    url: jdbc:postgresql://postgres:5432/yuxi_know
    username: ${DB_USER}
    password: ${DB_PASSWORD}
    driver-class-name: org.postgresql.Driver
    hikari:
      schema: auth_schema
  jpa:
    hibernate:
      ddl-auto: update
    properties:
      hibernate:
        default_schema: auth_schema
  data:
    redis:
      host: ${REDIS_HOST:redis}
      port: ${REDIS_PORT:6379}
      password: ${REDIS_PASSWORD:}

# JWT Configuration
jwt:
  secret: ${JWT_SECRET:your-256-bit-secret-key-here-change-in-production}
  access-expiration: 3600000    # 1 hour
  refresh-expiration: 604800000 # 7 days
  issuer: yuxi-know

# gRPC Configuration
grpc:
  server:
    port: 9001

# Nacos Configuration
spring:
  cloud:
    nacos:
      discovery:
        server-addr: ${NACOS_SERVER:nacos:8848}
        namespace: ${NACOS_NAMESPACE:public}
        group: DEFAULT_GROUP
```

### Environment Variables Required
- `DB_USER` - Database username
- `DB_PASSWORD` - Database password
- `JWT_SECRET` - JWT signing secret (256-bit for HS256)
- `REDIS_HOST` - Redis host
- `REDIS_PORT` - Redis port
- `NACOS_SERVER` - Nacos server address

## Testing

### Manual Testing Steps

1. **Start Services**
```bash
docker compose up -d postgres redis nacos
cd java/auth-service
mvn spring-boot:run
```

2. **Initialize Super Admin**
```bash
curl -X POST http://localhost:8081/api/auth/initialize-admin \
  -H "Content-Type: application/json" \
  -d '{
    "username": "admin",
    "password": "Admin@123",
    "email": "admin@yuxi.com",
    "phoneNumber": "13800138000"
  }'
```

3. **Login**
```bash
curl -X POST http://localhost:8081/api/auth/token \
  -H "Content-Type: application/json" \
  -d '{
    "username": "admin",
    "password": "Admin@123"
  }'
```

4. **Validate Token**
```bash
curl -X GET http://localhost:8081/api/auth/validate \
  -H "Authorization: Bearer <access_token>"
```

5. **Refresh Token**
```bash
curl -X POST http://localhost:8081/api/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{
    "refreshToken": "<refresh_token>"
  }'
```

6. **Logout**
```bash
curl -X POST http://localhost:8081/api/auth/logout \
  -H "Authorization: Bearer <access_token>"
```

### gRPC Testing with grpcurl

1. **List Services**
```bash
grpcurl -plaintext localhost:9001 list
```

2. **Login**
```bash
grpcurl -plaintext -d '{
  "username": "admin",
  "password": "Admin@123",
  "grantType": "password"
}' localhost:9001 yuxi.auth.AuthService/Login
```

3. **Validate Token**
```bash
grpcurl -plaintext -d '{
  "token": "<access_token>"
}' localhost:9001 yuxi.auth.AuthService/ValidateToken
```

## Integration with Other Services

Other services can use Auth Service for authentication:

### REST API Call Example (Java)
```java
@Service
public class AuthClient {
    private final RestTemplate restTemplate;
    
    public TokenValidationResponse validateToken(String token) {
        String url = "http://auth-service:8081/api/auth/validate";
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + token);
        
        return restTemplate.exchange(
            url,
            HttpMethod.GET,
            new HttpEntity<>(headers),
            TokenValidationResponse.class
        ).getBody();
    }
}
```

### gRPC Call Example (Java)
```java
@Service
public class AuthGrpcClient {
    @GrpcClient("auth-service")
    private AuthServiceGrpc.AuthServiceBlockingStub authServiceStub;
    
    public ValidationResponse validateToken(String token) {
        TokenRequest request = TokenRequest.newBuilder()
            .setToken(token)
            .build();
        return authServiceStub.validateToken(request);
    }
}
```

## Next Steps

1. ✅ Auth Service Complete
2. ⏭️ Implement User Service (CRUD operations, department management)
3. ⏭️ Implement System Service (configuration, model providers)
4. ⏭️ Implement Task Service (async task orchestration)
5. ⏭️ Implement Knowledge Service (KB management, file upload)
6. ⏭️ Implement Chat Service (LangGraph integration)
7. ⏭️ Implement Graph Service (Neo4j integration)

## Notes

- All passwords are hashed with BCrypt (strength 10)
- Tokens are signed with HS256 (change to RS256 for production with key rotation)
- Token blacklist uses Redis with automatic TTL cleanup
- Super admin can only be initialized once (checks for existing users)
- Both REST and gRPC APIs are fully functional
- Global exception handler provides consistent error responses
- Service is registered with Nacos for service discovery
