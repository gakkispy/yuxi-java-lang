# Java Microservices Service Baseline

This document records the current Java service baseline (structure, ports, and conventions) for local development.

## Standard Service Structure

```
{service-name}/
├── pom.xml
├── src/
│   ├── main/
│   │   ├── java/com/yuxi/{service}/
│   │   │   ├── {Service}Application.java      # Main application
│   │   │   ├── config/                         # Configuration classes
│   │   │   ├── controller/                     # REST API controllers
│   │   │   ├── grpc/                          # gRPC service implementations
│   │   │   ├── service/                       # Business logic
│   │   │   ├── repository/                    # Data access
│   │   │   ├── entity/                        # JPA entities
│   │   │   └── dto/                           # Data transfer objects
│   │   └── resources/
│   │       ├── application.yml                # Base config
│   │       └── application-dev.yml            # Dev config
│   └── test/
│       └── java/com/yuxi/{service}/
│           └── {Service}ApplicationTests.java
```

## Active Services and Default Ports

| Service | HTTP | Dubbo |
|---|---:|---:|
| auth-service | 8081 | 20881 |
| user-service | 8082 | 20882 |
| chat-service | 8083 | 20883 |
| knowledge-service | 8084 | 20884 |
| task-service | 8085 | 20885 |
| system-service | 8086 | 20886 |
| graph-service | 8087 | 20887 |
| agent-service | 8088 | 20888 |
| evaluation-service | 8089 | 20889 |
| mindmap-service | 8090 | 20890 |
| mcp-service | 8091 | 20891 |
| doc-processing-service | 8092 | 20892 |
| gateway-service | 8000 | - |

## Configuration Rules

1. Keep one unique default HTTP port per service.
2. Prefer environment-overridable config format: `${SERVER_PORT:xxxx}`.
3. Keep one unique default gRPC port per gRPC-enabled service.
4. Avoid duplicated YAML root keys (for example duplicated `spring:` blocks).
5. Register all service endpoints in root `README.md` after any port change.

## Common Dependencies

Most services include:
- Spring Boot 3.x
- Spring Cloud Alibaba (Nacos)
- Spring Data (JPA/R2DBC depending on service)
- PostgreSQL driver
- Apache Dubbo
- gRPC Spring Boot Starter (only in gRPC-enabled services)
- Lombok
- Common module

## Build Instructions

```bash
# Build all services
cd java
mvn clean install

# Build specific service
cd auth-service
mvn clean package

# Run specific service
mvn spring-boot:run
```
