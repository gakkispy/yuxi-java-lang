# User Service Implementation Complete ✅

## Overview
User Service provides complete user and department management, including CRUD operations, profile management, and avatar upload via MinIO.

## Architecture
- **HTTP REST API**: Port 8082
- **gRPC API**: Port 9002
- **Database**: PostgreSQL (user_schema)
- **File Storage**: MinIO (avatars bucket)

## Components Implemented

### 1. Entities
- **User.java** - User entity with username, password, email, phoneNumber, role, avatarUrl, departmentId, isActive
- **Department.java** - Department entity with name, description, parentId, timestamps

### 2. Repositories
- **UserRepository.java** 
  - Custom queries: findByUsername, findByPhoneNumber, findByEmail
  - Existence checks: existsByUsername, existsByPhoneNumber, existsByEmail
  - Advanced search: searchUsers with keyword, departmentId, role filters
  - Department user count: countByDepartmentId
  
- **DepartmentRepository.java**
  - findByName, existsByName
  - findByParentId, existsByParentId (for hierarchy validation)

### 3. Services

#### UserService
- **createUser** - Validate uniqueness (username, phone, email), check department, hash password
- **getUser** - Fetch user with department name
- **updateUser** - Validate changes, update fields, re-hash password if changed
- **deleteUser** - Delete user
- **listUsers** - Pagination with keyword search, department filter, role filter
- **updateProfile** - User self-update (email, phone, avatar, password change with old password verification)

#### DepartmentService
- **createDepartment** - Validate name uniqueness, check parent department
- **updateDepartment** - Validate changes, prevent circular reference (dept as its own parent)
- **deleteDepartment** - Check for users in dept, check for child departments
- **listDepartments** - Pagination with user count
- **getDepartment** - Fetch single department with user count

#### MinioService
- **uploadFile** - Upload any file to MinIO with UUID filename
- **uploadAvatar** - Upload avatar with validation (image type, max 5MB)

### 4. Controllers

#### UserController (REST API)
- `POST /api/users` - Create user
- `GET /api/users/{userId}` - Get user
- `PUT /api/users/{userId}` - Update user
- `DELETE /api/users/{userId}` - Delete user
- `GET /api/users` - List users (with pagination, keyword, departmentId, role filters)
- `GET /api/users/profile` - Get current user profile (uses X-User-Id header)
- `PUT /api/users/profile` - Update current user profile
- `POST /api/users/avatar` - Upload avatar

#### DepartmentController (REST API)
- `POST /api/departments` - Create department
- `GET /api/departments/{id}` - Get department
- `PUT /api/departments/{id}` - Update department
- `DELETE /api/departments/{id}` - Delete department
- `GET /api/departments` - List departments (with pagination)

#### UserGrpcService (gRPC API)
- `CreateUser` - User creation
- `GetUser` - Get user by ID
- `UpdateUser` - Update user
- `DeleteUser` - Delete user
- `ListUsers` - List with pagination and filters
- `GetProfile` - Get current user profile
- `UpdateProfile` - Update current user profile
- `UploadAvatar` - Streaming avatar upload
- `CreateDepartment` - Create department
- `ListDepartments` - List departments with pagination
- `UpdateDepartment` - Update department
- `DeleteDepartment` - Delete department

### 5. DTOs
- **CreateUserRequest** - username, password, email, phoneNumber, role, departmentId (with validation)
- **UpdateUserRequest** - All fields optional (username, email, phoneNumber, role, avatarUrl, departmentId, password, isActive)
- **UpdateProfileRequest** - email, phoneNumber, avatarUrl, oldPassword, newPassword (for user self-update)
- **UserResponse** - Complete user info with departmentName
- **DepartmentRequest** - name, description, parentId
- **DepartmentResponse** - Complete department info with userCount

### 6. Configuration
- **SecurityConfig** - BCryptPasswordEncoder bean
- **MinioConfig** - MinioClient bean
- **GlobalExceptionHandler** - Centralized exception handling

## Features

### User Management
- ✅ User CRUD operations
- ✅ Username/email/phone uniqueness validation
- ✅ BCrypt password hashing
- ✅ Profile self-management
- ✅ Password change with old password verification
- ✅ Avatar upload via MinIO
- ✅ User activation/deactivation
- ✅ Advanced search (keyword, department, role)
- ✅ Pagination support

### Department Management
- ✅ Department CRUD operations
- ✅ Department hierarchy (parent-child relationships)
- ✅ Circular reference prevention
- ✅ User count per department
- ✅ Prevent deletion of departments with users
- ✅ Prevent deletion of departments with children

### File Storage
- ✅ MinIO integration
- ✅ Avatar upload with validation (image type, size limit)
- ✅ UUID-based file naming
- ✅ Public URL generation

### Security
- ✅ BCrypt password hashing (strength 10)
- ✅ Password change requires old password
- ✅ User active status check
- ✅ File type and size validation for avatars

## Configuration

### Application Properties (application.yml)
```yaml
spring:
  application:
    name: user-service
  datasource:
    url: jdbc:postgresql://postgres:5432/yuxi_know
    username: ${DB_USER}
    password: ${DB_PASSWORD}
    hikari:
      schema: user_schema
  jpa:
    hibernate:
      ddl-auto: update
    properties:
      hibernate:
        default_schema: user_schema

# MinIO Configuration
minio:
  endpoint: ${MINIO_ENDPOINT:http://minio:9000}
  access-key: ${MINIO_ACCESS_KEY:minioadmin}
  secret-key: ${MINIO_SECRET_KEY:minioadmin}
  bucket-name: ${MINIO_BUCKET:yuxi-know}

# Nacos
spring.cloud.nacos:
  discovery:
    server-addr: ${NACOS_SERVER:nacos:8848}

# gRPC
grpc:
  server:
    port: 9002
```

### Environment Variables Required
- `DB_HOST`, `DB_PORT`, `DB_NAME` - Database connection
- `DB_USER`, `DB_PASSWORD` - Database credentials
- `MINIO_ENDPOINT` - MinIO server URL
- `MINIO_ACCESS_KEY`, `MINIO_SECRET_KEY` - MinIO credentials
- `MINIO_BUCKET` - MinIO bucket name
- `NACOS_SERVER` - Nacos server address

## Testing

### REST API Testing

1. **Create User**
```bash
curl -X POST http://localhost:8082/api/users \
  -H "Content-Type: application/json" \
  -d '{
    "username": "testuser",
    "password": "Test@123",
    "email": "test@example.com",
    "phoneNumber": "13800138001",
    "role": "user",
    "departmentId": 1
  }'
```

2. **List Users**
```bash
curl "http://localhost:8082/api/users?page=1&pageSize=10&keyword=test&departmentId=1&role=user"
```

3. **Upload Avatar**
```bash
curl -X POST http://localhost:8082/api/users/avatar \
  -H "X-User-Id: 1" \
  -F "file=@avatar.jpg"
```

4. **Create Department**
```bash
curl -X POST http://localhost:8082/api/departments \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Engineering",
    "description": "Engineering Department",
    "parentId": null
  }'
```

5. **Update Profile**
```bash
curl -X PUT http://localhost:8082/api/users/profile \
  -H "X-User-Id: 1" \
  -H "Content-Type: application/json" \
  -d '{
    "email": "newemail@example.com",
    "oldPassword": "OldPass@123",
    "newPassword": "NewPass@123"
  }'
```

### gRPC Testing with grpcurl

1. **Create User**
```bash
grpcurl -plaintext -d '{
  "username": "grpcuser",
  "password": "Test@123",
  "email": "grpc@example.com",
  "phone_number": "13800138002",
  "role": "user"
}' localhost:9002 yuxi.user.UserService/CreateUser
```

2. **List Users**
```bash
grpcurl -plaintext -d '{
  "pagination": {"page": 1, "page_size": 10},
  "keyword": "test"
}' localhost:9002 yuxi.user.UserService/ListUsers
```

3. **Upload Avatar (streaming)**
```bash
# Requires custom client for streaming
```

## Integration with Other Services

### Authentication via Auth Service
User Service expects authenticated requests with `X-User-Id` header for profile operations. This header should be injected by API Gateway after token validation via Auth Service.

### Example: API Gateway Integration
```java
// Gateway should validate token with Auth Service and inject user info
if (isProfileEndpoint(request)) {
    String token = extractToken(request);
    ValidationResponse validation = authServiceClient.validateToken(token);
    request.addHeader("X-User-Id", validation.getUserId());
}
```

### Example: Inter-service gRPC Call
```java
@Service
public class SomeOtherService {
    @GrpcClient("user-service")
    private UserServiceGrpc.UserServiceBlockingStub userServiceStub;
    
    public UserResponse getUserInfo(int userId) {
        GetUserRequest request = GetUserRequest.newBuilder()
            .setUserId(userId)
            .build();
        return userServiceStub.getUser(request);
    }
}
```

## Database Schema

### users table (user_schema)
```sql
CREATE TABLE user_schema.users (
    id SERIAL PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    email VARCHAR(100),
    phone_number VARCHAR(20),
    role VARCHAR(20) NOT NULL,
    avatar_url VARCHAR(500),
    department_id INTEGER,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP,
    FOREIGN KEY (department_id) REFERENCES user_schema.departments(id)
);
```

### departments table (user_schema)
```sql
CREATE TABLE user_schema.departments (
    id SERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(500),
    parent_id INTEGER,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP,
    FOREIGN KEY (parent_id) REFERENCES user_schema.departments(id)
);
```

## Validation Rules

### User Creation
- Username: 3-50 characters, required, unique
- Password: min 6 characters, required
- Email: valid email format, unique (if provided)
- Phone: Chinese mobile format (^1[3-9]\d{9}$), unique (if provided)
- Role: required
- Department: must exist (if provided)

### Avatar Upload
- File type: image/* only
- Max size: 5MB
- Stored in MinIO: avatars/ folder
- Filename: UUID + original extension

### Department
- Name: required, max 100 chars, unique
- Description: max 500 chars
- Parent ID: must exist, cannot be self
- Cannot delete if has users or child departments

## Next Steps

1. ✅ Auth Service Complete
2. ✅ User Service Complete
3. ⏭️ Implement System Service (configuration, model providers, health checks)
4. ⏭️ Implement Task Service (async task orchestration)
5. ⏭️ Implement Knowledge Service (KB management, document processing)
6. ⏭️ Implement Chat Service (LangGraph integration, streaming)
7. ⏭️ Implement Graph Service (Neo4j operations)

## Notes

- User passwords are hashed with BCrypt (never stored in plain text)
- Profile update allows password change only with old password verification
- Avatar files are stored in MinIO with UUID names to prevent conflicts
- Department hierarchy supports unlimited depth but prevents circular references
- User search supports keyword matching across username, email, and phone number
- All REST and gRPC APIs have comprehensive error handling
- Service is registered with Nacos for service discovery
- Both REST (port 8082) and gRPC (port 9002) APIs are fully functional
