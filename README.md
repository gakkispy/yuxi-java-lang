# Yuxi-Know Java 微服务

🚧 **当前状态**: Java 微服务迁移进行中（核心链路可用，部分 Python 能力待对齐）

This directory contains the Java microservices implementation of Yuxi-Know backend. Migration from the FastAPI/Python monolith is **in progress** and is tracked with route/agent capability parity.

## Architecture

Based on Spring Boot 3.x + Spring Cloud Alibaba + Nacos + Apache Dubbo architecture.

### Microservices

| Service | HTTP Port | Dubbo Port | Description |
|---------|-----------|------------|-------------|
| auth-service | 8081 | 20881 | Authentication & JWT management |
| user-service | 8082 | 20882 | User profile & department management |
| chat-service | 8083 | 20883 | Chat sessions & message history |
| knowledge-service | 8084 | 20884 | Knowledge base CRUD & file management |
| task-service | 8085 | 20885 | Background task orchestration |
| system-service | 8086 | 20886 | System configuration & model providers |
| graph-service | 8087 | 20887 | Knowledge graph operations (Neo4j) |
| agent-service | 8088 | 20888 | LangGraph4j agent execution & RAG |
| evaluation-service | 8089 | 20889 | Evaluation execution & reports |
| mindmap-service | 8090 | 20890 | Mindmap generation |
| mcp-service | 8091 | 20891 | MCP integration endpoints |
| doc-processing-service | 8092 | 20892 | Document parsing/extraction pipeline |
| gateway-service | 8000 | - | Unified API gateway |

> Notes:
> - Dubbo ports above are service defaults by convention.
> - Some services also expose internal gRPC ports; see each service `application.yml`.

### Shared Modules

- **common**: Shared DTOs, utilities, exception handling, logging
- **yuxi-api**: Dubbo service interfaces and API definitions

## Prerequisites

- Java 21 (LTS)
- Maven 3.9+
- Docker & Docker Compose (for Nacos, PostgreSQL, etc.)
- IntelliJ IDEA (recommended)

## Quick Start

### 1. Build All Services

```bash
cd java
mvn clean install
```

### 2. Start Infrastructure

```bash
# From project root
docker compose up -d nacos postgres milvus neo4j minio redis
```

### 3. Run Individual Service

```bash
cd auth-service
mvn spring-boot:run
```

Or run from IDE (recommended for development).

### 4. Access Nacos Console

- URL: http://localhost:8848/nacos
- Username: nacos
- Password: nacos

## Development

### Hot Reload

Spring Boot DevTools is configured for all services. Code changes will trigger automatic restart.

### Code Style

- Follow standard Java conventions
- Use Lombok for boilerplate reduction
- Use MapStruct for DTO mapping
- Apply proper validation annotations

### Testing

```bash
# Run unit tests
mvn test

# Run integration tests
mvn verify
```

### Knowledge Regression Script

- Real semantic retrieval regression (PowerShell):

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run-knowledge-semantic-regression.ps1 -EnvFile .env
```

- Script file: `scripts/run-knowledge-semantic-regression.ps1`
- Parity review snapshot: `scripts/KNOWLEDGE_SERVICE_PARITY_REVIEW_20260303.md`

## Project Structure

```
java/
├── pom.xml                    # Parent POM
├── common/                    # Shared utilities
├── proto/                     # gRPC definitions
├── auth-service/             # Authentication service
├── user-service/             # User management service
├── chat-service/             # Chat service
├── knowledge-service/        # Knowledge base service
├── graph-service/            # Graph service
├── system-service/           # System config service
├── task-service/             # Task orchestration service
├── agent-service/            # AI agent service
├── evaluation-service/       # Evaluation service
└── mindmap-service/          # Mindmap service
```

## Migration Status

Current migration state is tracked as **capability parity** (Python routers/agents → Java services), not only scaffold completion.

- ✅ Infrastructure and core microservice skeleton completed
- ✅ Knowledge domain has broad API parity and compatibility endpoints
- ⚠️ Chat/Agent domain has partial parity; several Python capabilities remain to migrate
- ⚠️ Evaluation and some auxiliary domains still require parity verification and follow-up implementation

For the detailed gap list and next actions, see `PYTHON_TO_JAVA_MIGRATION_STATUS.md` in this directory.

## License

Same as parent project.
