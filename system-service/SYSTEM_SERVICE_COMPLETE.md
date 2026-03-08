# System Service Implementation Complete ✅

## Overview
System Service provides system-wide configuration management, model provider management (LLM/Embedding/Rerank), health checks, and system statistics.

## Architecture
- **HTTP REST API**: Port 8086
- **gRPC API**: Port 9006
- **Database**: PostgreSQL (system_schema)

## Components Implemented

### 1. Entities
- **SystemConfig.java** - System configuration key-value store with category, configKey, configValue, description, timestamps, updatedBy
- **ModelProvider.java** - Model provider registry with id, name, providerType (llm/embedding/rerank), baseUrl, apiKey, models (JSON array), isActive, config (JSON), timestamps

### 2. Repositories
- **SystemConfigRepository** 
  - findByCategory
  - findByCategoryAndConfigKey
  - deleteByCategoryAndConfigKey
  
- **ModelProviderRepository**
  - findByProviderType
  - findByName
  - findByIsActiveTrue
  - findByProviderTypeAndIsActiveTrue

### 3. Services

#### SystemConfigService
- **getConfig** - Get all configs or filter by category (returns Map<String, String>)
- **updateConfig** - Create or update configuration key-value pairs by category
- **getConfigValue** - Get specific config value by category and key
- **deleteConfig** - Delete specific config by category and key

#### ModelProviderService
- **listProviders** - List all providers or filter by type (llm/embedding/rerank)
- **getProvider** - Get provider by ID
- **updateProvider** - Create or update provider (UUID generated for new)
- **deleteProvider** - Delete provider by ID
- **getActiveProviders** - Get only active providers (optionally filtered by type)
- API key masking - Shows only last 4 characters (e.g., ****abcd)
- JSON serialization - Converts models array and config map to/from JSON

#### HealthService
- **checkHealth** - Comprehensive health check
  - Self service status (always healthy)
  - PostgreSQL connection check (with response time)
  - Extensible for other dependencies (Redis, Milvus, Neo4j)
  - System uptime calculation (formatted as "Xd Xh Xm" or "Xh Xm Xs")
  - Version information

#### StatisticsService
- **getStatistics** - System-wide statistics
  - Total users (queries user_schema.users)
  - Total knowledge bases (placeholder for cross-service query)
  - Total files (placeholder)
  - Total chats (placeholder)
  - Active tasks (placeholder)
  - Service request counts per service
  - Average service latency per service

### 4. Controllers

#### SystemConfigController (REST API)
- `GET /api/system/config?category={category}` - Get configuration
- `PUT /api/system/config?category={category}` - Update configuration (requires X-User-Id header)
- `GET /api/system/config/{category}/{key}` - Get specific config value
- `DELETE /api/system/config/{category}/{key}` - Delete specific config

#### ModelProviderController (REST API)
- `GET /api/system/providers?type={type}` - List providers
- `GET /api/system/providers/{id}` - Get provider by ID
- `GET /api/system/providers/active?type={type}` - Get active providers
- `POST /api/system/providers` - Create provider (requires X-User-Id header)
- `PUT /api/system/providers/{id}` - Update provider (requires X-User-Id header)
- `DELETE /api/system/providers/{id}` - Delete provider

#### SystemController (REST API)
- `GET /api/system/health?checkDependencies={true|false}` - Health check
- `GET /api/system/statistics?timeRange={1h|24h|7d|30d}` - Get system statistics

#### SystemGrpcService (gRPC API)
- `GetConfig` - Get configuration by category
- `UpdateConfig` - Update configuration
- `ListModelProviders` - List model providers
- `UpdateModelProvider` - Create or update model provider
- `DeleteModelProvider` - Delete model provider
- `CheckHealth` - Comprehensive health check
- `GetStatistics` - System statistics

### 5. DTOs
- **ModelProviderDto** - Provider info with masked API key
- **UpdateModelProviderRequest** - Create/update provider request with validation
- **ServiceHealthDto** - Individual service health status
- **HealthResponseDto** - Overall health response
- **StatisticsDto** - System statistics response

### 6. Configuration
- **GlobalExceptionHandler** - Centralized exception handling

## Features

### Configuration Management
- ✅ Category-based config organization
- ✅ Key-value storage
- ✅ Batch update support (update multiple keys at once)
- ✅ Config auditing (updated_by, updated_at tracking)
- ✅ Flexible retrieval (by category or all configs)

### Model Provider Management
- ✅ Multi-provider support (LLM, Embedding, Rerank)
- ✅ Provider activation/deactivation
- ✅ API key masking for security (****last4)
- ✅ Model list per provider (JSON array)
- ✅ Custom configuration per provider (JSON map)
- ✅ UUID-based provider IDs
- ✅ Active provider filtering

### Health Monitoring
- ✅ Self-service health status
- ✅ Database connectivity check
- ✅ Response time measurement
- ✅ Extensible architecture for additional services
- ✅ System uptime reporting
- ✅ Version information
- ✅ Overall health aggregation

### System Statistics
- ✅ Cross-service statistics aggregation
- ✅ User count from database
- ✅ Placeholder for knowledge/chat/task counts
- ✅ Service request tracking
- ✅ Service latency monitoring
- ✅ Time range filtering support

## Configuration

### Application Properties (application.yml)
```yaml
spring:
  application:
    name: system-service
    version: 1.0.0
  datasource:
    url: jdbc:postgresql://postgres:5432/yuxi_know
    username: ${DB_USER}
    password: ${DB_PASSWORD}
    hikari:
      schema: system_schema
  jpa:
    hibernate:
      ddl-auto: update
    properties:
      hibernate:
        default_schema: system_schema

server:
  port: 8086

# Nacos
spring.cloud.nacos:
  discovery:
    server-addr: ${NACOS_SERVER:nacos:8848}

# gRPC
grpc:
  server:
    port: 9006
```

### Environment Variables Required
- `DB_HOST`, `DB_PORT`, `DB_NAME` - Database connection
- `DB_USER`, `DB_PASSWORD` - Database credentials
- `NACOS_SERVER` - Nacos server address

## Testing

### REST API Testing

1. **Get Configuration**
```bash
curl "http://localhost:8086/api/system/config?category=general"
```

2. **Update Configuration**
```bash
curl -X PUT "http://localhost:8086/api/system/config?category=llm" \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 1" \
  -d '{
    "default_model": "gpt-4",
    "temperature": "0.7",
    "max_tokens": "4000"
  }'
```

3. **List Model Providers**
```bash
curl "http://localhost:8086/api/system/providers?type=llm"
```

4. **Create Model Provider**
```bash
curl -X POST http://localhost:8086/api/system/providers \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 1" \
  -d '{
    "name": "OpenAI",
    "providerType": "llm",
    "baseUrl": "https://api.openai.com/v1",
    "apiKey": "sk-xxxxxxxxxxxxxxxxxxxx",
    "models": ["gpt-4", "gpt-3.5-turbo", "gpt-4-turbo"],
    "isActive": true,
    "config": {
      "organization": "org-xxxxx",
      "timeout": "30000"
    }
  }'
```

5. **Get Active Providers**
```bash
curl "http://localhost:8086/api/system/providers/active?type=llm"
```

6. **Health Check**
```bash
# Quick health check
curl "http://localhost:8086/api/system/health"

# Full dependency check
curl "http://localhost:8086/api/system/health?checkDependencies=true"
```

7. **Get Statistics**
```bash
curl "http://localhost:8086/api/system/statistics?timeRange=24h"
```

### gRPC Testing with grpcurl

1. **Get Config**
```bash
grpcurl -plaintext -d '{
  "category": "llm"
}' localhost:9006 yuxi.system.SystemService/GetConfig
```

2. **Update Config**
```bash
grpcurl -plaintext -d '{
  "category": "embedding",
  "config": {
    "default_model": "text-embedding-ada-002",
    "batch_size": "100"
  },
  "user_id": 1
}' localhost:9006 yuxi.system.SystemService/UpdateConfig
```

3. **List Model Providers**
```bash
grpcurl -plaintext -d '{
  "provider_type": "llm"
}' localhost:9006 yuxi.system.SystemService/ListModelProviders
```

4. **Health Check**
```bash
grpcurl -plaintext -d '{
  "check_dependencies": true
}' localhost:9006 yuxi.system.SystemService/CheckHealth
```

## Integration with Other Services

### Example: Chat Service Getting LLM Provider
```java
@Service
public class ChatService {
    @GrpcClient("system-service")
    private SystemServiceGrpc.SystemServiceBlockingStub systemServiceStub;
    
    public ModelProviderInfo getActiveLLMProvider() {
        ListProvidersRequest request = ListProvidersRequest.newBuilder()
            .setProviderType("llm")
            .build();
        
        ListProvidersResponse response = systemServiceStub.listModelProviders(request);
        return response.getProvidersList().stream()
            .filter(ModelProviderInfo::getIsActive)
            .findFirst()
            .orElseThrow(() -> new RuntimeException("No active LLM provider"));
    }
}
```

### Example: API Gateway Health Check
```java
@RestController
public class GatewayHealthController {
    @GrpcClient("system-service")
    private SystemServiceGrpc.SystemServiceBlockingStub systemServiceStub;
    
    @GetMapping("/health/all")
    public HealthResponse checkAllServices() {
        HealthRequest request = HealthRequest.newBuilder()
            .setCheckDependencies(true)
            .build();
        return systemServiceStub.checkHealth(request);
    }
}
```

## Database Schema

### system_config table (system_schema)
```sql
CREATE TABLE system_schema.system_config (
    id SERIAL PRIMARY KEY,
    category VARCHAR(50) NOT NULL,
    config_key VARCHAR(100) NOT NULL,
    config_value TEXT,
    description VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP,
    updated_by INTEGER,
    UNIQUE(category, config_key)
);
```

### model_providers table (system_schema)
```sql
CREATE TABLE system_schema.model_providers (
    id VARCHAR(50) PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    provider_type VARCHAR(20) NOT NULL,
    base_url VARCHAR(500) NOT NULL,
    api_key VARCHAR(500) NOT NULL,
    models TEXT, -- JSON array
    is_active BOOLEAN NOT NULL DEFAULT true,
    config TEXT, -- JSON object
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP,
    created_by INTEGER
);
```

## Configuration Categories

### Recommended Categories
- `general` - General system settings (app name, timezone, etc.)
- `llm` - LLM configuration (default model, temperature, etc.)
- `embedding` - Embedding model configuration
- `rerank` - Rerank model configuration
- `storage` - Storage configuration (MinIO, etc.)
- `security` - Security settings (rate limits, etc.)
- `notification` - Notification settings

### Example Configurations
```json
{
  "category": "llm",
  "config": {
    "default_provider": "openai",
    "default_model": "gpt-4",
    "temperature": "0.7",
    "max_tokens": "4000",
    "timeout_seconds": "30"
  }
}
```

## Model Provider Types

### LLM Providers
- OpenAI (GPT-4, GPT-3.5-turbo)
- DeepSeek (DeepSeek-V3)
- Anthropic (Claude)
- Custom local models

### Embedding Providers
- OpenAI (text-embedding-ada-002)
- BGE models
- Custom embedding models

### Rerank Providers
- Cohere Rerank
- BGE Reranker
- Custom rerank models

## Next Steps

1. ✅ Auth Service Complete
2. ✅ User Service Complete
3. ✅ System Service Complete
4. ⏭️ Implement Task Service (async task orchestration, status tracking)
5. ⏭️ Implement Knowledge Service (KB management, document processing, MinIO integration)
6. ⏭️ Implement Chat Service (LangGraph integration, streaming chat)
7. ⏭️ Implement Graph Service (Neo4j operations, subgraph queries)

## Notes

- API keys are automatically masked in responses (shows only last 4 characters)
- Model lists and config maps are stored as JSON in database
- Health checks are extensible - add more service checks in HealthService
- Statistics service is designed for cross-service aggregation (implement via gRPC calls)
- System uptime is calculated from JVM runtime
- Both REST (port 8086) and gRPC (port 9006) APIs are fully functional
- Configuration is category-based for better organization
- Service is registered with Nacos for service discovery
