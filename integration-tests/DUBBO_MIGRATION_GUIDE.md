# Integration Tests - Dubbo Migration

## Overview

The integration tests have been updated to work with the Dubbo-based microservices architecture. While the tests primarily use HTTP REST APIs (via WebClient), Dubbo support has been added for direct service-to-service testing scenarios.

## Test Types

### 1. HTTP-based Tests (Current Approach)
- Uses `WebClient` to test REST endpoints
- Tests user-facing APIs
- Validates end-to-end workflows
- **No changes required** - all existing tests continue to work

### 2. Dubbo-based Tests (Optional)
- Uses `@DubboReference` for direct service invocation
- Tests internal service communication
- Validates RPC-level contracts
- Useful for performance testing and contract verification

## Configuration

### application-test.yml

```yaml
spring:
  application:
    name: integration-tests
    
# Service URLs for HTTP testing
agent:
  service:
    url: http://localhost:8088
    
doc-processing:
  service:
    url: http://localhost:8084
    
evaluation:
  service:
    url: http://localhost:8089
    
mcp:
  service:
    url: http://localhost:8090

# Dubbo configuration for RPC testing (optional)
dubbo:
  application:
    name: integration-tests
  registry:
    address: nacos://localhost:8848
    parameters:
      namespace: dev
      group: yuxi-know
  consumer:
    timeout: 30000
    check: false  # Don't check service availability at startup
    
test:
  timeout:
    seconds: 30
  retry:
    attempts: 3
```

## Creating Dubbo-based Tests

### Example: Direct Dubbo Service Testing

```java
package com.yuxi.integration.dubbo;

import com.yuxi.api.agent.AgentService;
import com.yuxi.api.agent.dto.*;
import com.yuxi.api.common.Status;
import org.apache.dubbo.config.annotation.DubboReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Direct Dubbo service invocation tests
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Dubbo Agent Service Tests")
class AgentServiceDubboIT {
    
    @DubboReference(version = "1.0.0", group = "yuxi-know", timeout = 30000)
    private AgentService agentService;
    
    @Test
    @DisplayName("Should complete LLM request via Dubbo")
    void testCompleteLLM() {
        // Prepare messages
        LLMMessage userMsg = LLMMessage.builder()
            .role("user")
            .content("Hello, how are you?")
            .build();
        
        List<LLMMessage> messages = new ArrayList<>();
        messages.add(userMsg);
        
        CompleteRequest request = CompleteRequest.builder()
            .provider("openai")
            .messages(messages)
            .temperature(0.7)
            .build();
        
        // Call service directly
        CompleteResponse response = agentService.complete(request);
        
        // Verify
        assertThat(response).isNotNull();
        assertThat(response.getStatus().getSuccess()).isTrue();
        assertThat(response.getContent()).isNotEmpty();
    }
    
    @Test
    @DisplayName("Should list agents via Dubbo")
    void testListAgents() {
        ListAgentsRequest request = new ListAgentsRequest();
        
        ListAgentsResponse response = agentService.listAgents(request);
        
        assertThat(response).isNotNull();
        assertThat(response.getStatus().getSuccess()).isTrue();
        assertThat(response.getAgents()).isNotEmpty();
    }
}
```

## Test Execution

### Run All Tests
```bash
cd java/integration-tests
mvn test
```

### Run Specific Test Class
```bash
mvn test -Dtest=AgentServiceIT
```

### Run with Dubbo Tests
```bash
mvn test -Dtest=*DubboIT
```

## Migration Notes

### What Changed
1. **pom.xml**: Added `yuxi-api` and Dubbo dependencies
2. **Test Config**: Added Dubbo registry configuration (optional)
3. **Documentation**: Updated to reflect Dubbo support

### What Stayed the Same
1. **All existing HTTP-based tests** - No changes needed
2. **Test infrastructure** (WebClient, TestContainers, etc.)
3. **Test execution process**

## Performance Considerations

### HTTP vs Dubbo Testing

| Aspect | HTTP Testing | Dubbo Testing |
|--------|-------------|---------------|
| **Speed** | Slower (HTTP overhead) | Faster (direct RPC) |
| **Realism** | High (tests actual API) | Lower (bypasses HTTP layer) |
| **Use Case** | End-to-end scenarios | Contract/performance testing |
| **Setup** | Simple (REST API) | Requires service registry |

### Recommendation
- **Primary**: Use HTTP-based tests for most scenarios
- **Secondary**: Use Dubbo tests for:
  - Performance benchmarking
  - Contract verification
  - Load testing
  - Service-to-service communication validation

## Troubleshooting

### Dubbo Connection Issues
```
Error: No provider available for service com.yuxi.api.agent.AgentService
```

**Solution**: Ensure services are running and registered in Nacos:
```bash
# Check service registration
curl http://localhost:8848/nacos/v1/ns/instance/list?serviceName=agent-service
```

### Timeout Issues
```
Error: Timeout waiting for response
```

**Solution**: Increase timeout in test configuration:
```java
@DubboReference(version = "1.0.0", group = "yuxi-know", timeout = 60000)
private AgentService agentService;
```

## Best Practices

1. **Use HTTP tests for user scenarios** - They test the actual API contract
2. **Use Dubbo tests for internal contracts** - Validate service interfaces directly
3. **Don't mix approaches in same test** - Keep HTTP and Dubbo tests separate
4. **Mock external dependencies** - Use WireMock for external HTTP calls
5. **Use TestContainers for infra** - PostgreSQL, Redis, Nacos containers

## Example Test Structure

```
integration-tests/
├── src/test/java/com/yuxi/integration/
│   ├── base/
│   │   └── BaseIntegrationTest.java          # HTTP-based base
│   ├── dubbo/
│   │   ├── BaseDubboTest.java                # Dubbo-based base
│   │   ├── AgentServiceDubboIT.java          # Direct Dubbo tests
│   │   └── ServiceCommunicationDubboIT.java  # RPC tests
│   ├── e2e/
│   │   └── WorkflowIT.java                   # End-to-end HTTP tests
│   └── agent/
│       └── AgentServiceIT.java               # HTTP API tests
```

## Migration Checklist

- [x] Added yuxi-api dependency
- [x] Added Dubbo dependencies
- [x] Updated documentation
- [x] HTTP tests still working (no changes needed)
- [ ] Created example Dubbo tests (optional)
- [ ] Added performance benchmarks (optional)

## Next Steps

1. **Review existing tests** - All HTTP-based tests should work without modification
2. **Consider Dubbo tests** - Add if needed for specific scenarios
3. **Update CI/CD** - Ensure test environment has Nacos available
4. **Monitor performance** - Compare HTTP vs Dubbo test execution times
