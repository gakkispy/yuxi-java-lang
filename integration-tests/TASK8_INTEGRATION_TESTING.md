# Task 8: Integration Testing

## Overview

This module contains comprehensive integration tests for Yuxi-Know Phase 3 services, including end-to-end workflow tests, performance tests, and service communication tests.

## Test Architecture

### Test Types

1. **Service Integration Tests**: Test individual service APIs
   - `AgentServiceIT`: Agent execution, tool usage, streaming
   - `DocumentProcessingServiceIT`: Document parsing, OCR, job management
   - `EvaluationServiceIT`: Test case management, execution, reporting
   - `MCPServiceIT`: Tool management, context handling, protocol messages

2. **End-to-End Workflow Tests** (`WorkflowIT`):
   - Document upload → processing → agent query workflow
   - Test case creation → execution → evaluation workflow
   - MCP tool registration → discovery → agent usage workflow
   - Multi-service context sharing

3. **Performance Tests** (`PerformanceIT`):
   - Concurrent agent requests (50+ simultaneous users)
   - Response time benchmarks
   - MCP tool execution performance
   - Batch evaluation performance
   - Large context handling

4. **Service Communication Tests** (`ServiceCommunicationIT`):
   - Agent → MCP tool execution
   - Evaluation → Agent testing
   - Error propagation between services
   - Timeout handling
   - Circuit breaker behavior

## Test Infrastructure

### Dependencies

- **REST Assured 5.3.2**: Fluent API testing
- **Testcontainers 1.19.3**: Isolated PostgreSQL for testing
- **WireMock 2.35.1**: HTTP service mocking
- **Awaitility 4.2.0**: Async operation testing
- **JMH 1.37**: Performance benchmarking
- **Reactor Test**: Reactive stream testing

### Configuration

Test configuration is in `application-test.properties`:

```properties
# Service URLs
agent.service.url=http://localhost:8088
doc-processing.service.url=http://localhost:8089
evaluation.service.url=http://localhost:8090
mcp.service.url=http://localhost:8091

# Test settings
test.timeout.seconds=30
test.retry.attempts=3
test.concurrent.users=10

# Performance settings
test.performance.warmup.iterations=5
test.performance.measurement.iterations=10
```

### Base Test Class

All integration tests extend `BaseIntegrationTest`:

```java
@SpringBootTest
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {
    protected WebClient agentClient;
    protected WebClient docProcessingClient;
    protected WebClient evaluationClient;
    protected WebClient mcpClient;
    
    @BeforeEach
    public void setUp() {
        // Initialize clients
        // Wait for services to be ready
    }
    
    protected void waitForService(WebClient client, int maxRetries) {
        // Retry logic for service readiness
    }
}
```

## Running Tests

### Prerequisites

All services must be running:

```bash
# Start all Phase 3 services
cd java/agent-service && mvn spring-boot:run
cd java/doc-processing-service && mvn spring-boot:run
cd java/evaluation-service && mvn spring-boot:run
cd java/mcp-service && mvn spring-boot:run
```

### Run All Tests

```bash
cd java/integration-tests
mvn clean verify
```

### Run Specific Test Suites

```bash
# Service integration tests
mvn test -Dtest=AgentServiceIT
mvn test -Dtest=DocumentProcessingServiceIT
mvn test -Dtest=EvaluationServiceIT
mvn test -Dtest=MCPServiceIT

# E2E workflow tests
mvn test -Dtest=WorkflowIT

# Performance tests
mvn test -Dtest=PerformanceIT

# Service communication tests
mvn test -Dtest=ServiceCommunicationIT
```

### Run Individual Test

```bash
mvn test -Dtest=AgentServiceIT#testSimpleChatExecution
```

## Test Coverage

### Agent Service Tests (5 tests)

1. **testSimpleChatExecution**: Basic agent execution
2. **testAgentWithToolExecution**: Agent uses calculator tool
3. **testAgentStreaming**: Streaming response
4. **testConversationState**: Multi-turn conversation
5. **testGetAgentState**: Session state retrieval

### Document Processing Tests (5 tests)

1. **testPDFProcessing**: PDF document upload and parsing
2. **testDOCXProcessing**: DOCX document processing (async)
3. **testOCRProcessing**: Image OCR with Tesseract (60s timeout)
4. **testListJobs**: List processing jobs
5. **testGetJobStatus**: Query job status

### Evaluation Service Tests (5 tests)

1. **testCreateTestCase**: Test case creation
2. **testExecuteTestCase**: Single test execution
3. **testBatchExecution**: Parallel batch execution
4. **testGetEvaluationResult**: Result retrieval with metrics
5. **testGetEvaluationSummary**: Summary statistics

### MCP Service Tests (7 tests)

1. **testGetServerInfo**: Server capabilities
2. **testRegisterTool**: Custom tool registration
3. **testListTools**: Tool discovery
4. **testExecuteCalculatorTool**: Built-in tool execution
5. **testMCPProtocolMessage**: Protocol message handling
6. **testCreateContext**: Context management
7. **testCreateResource**: Resource management

### E2E Workflow Tests (5 tests)

1. **testDocumentToAgentWorkflow**: Upload → Process → Query (4 steps)
2. **testEvaluationWorkflow**: Create → Execute → Evaluate → Report (5 steps)
3. **testMCPToolWorkflow**: Register → Discover → Execute → Agent Use (4 steps)
4. **testContextSharingWorkflow**: Multi-service context (4 steps)

### Performance Tests (6 tests)

1. **testConcurrentAgentRequests**: 50 concurrent requests
2. **testAgentResponseTime**: Sub-5-second response
3. **testMCPToolExecutionPerformance**: Sub-500ms average
4. **testRapidSequentialRequests**: 100 sequential requests
5. **testEvaluationBatchPerformance**: Batch execution timing
6. **testLargeContextHandling**: Large payload performance

### Service Communication Tests (5 tests)

1. **testAgentToMCPCommunication**: Agent calls MCP tool
2. **testEvaluationToAgentCommunication**: Evaluation calls Agent
3. **testErrorPropagation**: Error handling across services
4. **testTimeoutHandling**: Timeout scenarios
5. **testCircuitBreakerBehavior**: Degradation handling

**Total: 38 integration tests**

## Test Utilities

### TestDataBuilder

Helper class for creating test data:

```java
// Agent request
Map<String, Object> request = TestDataBuilder.buildAgentRequest(
    "Hello", "simple-chat", "session-123"
);

// Test case
Map<String, Object> testCase = TestDataBuilder.buildTestCase(
    "My Test", "Input", "Expected", "agent-id", "category"
);

// MCP tool
Map<String, Object> tool = TestDataBuilder.buildMCPTool(
    "my_tool", "Description", inputSchema, "utility"
);

// MCP context
Map<String, Object> context = TestDataBuilder.buildMCPContext(
    "session-id", "CONVERSATION"
);

// Session/User IDs
String sessionId = TestDataBuilder.generateSessionId();
String userId = TestDataBuilder.generateUserId();
```

## Test Patterns

### Async Testing with Awaitility

For operations that complete asynchronously:

```java
await().atMost(Duration.ofSeconds(60))
    .pollInterval(Duration.ofSeconds(3))
    .until(() -> {
        Map<String, Object> status = client.get()
            .uri("/api/v1/jobs/{id}", jobId)
            .retrieve()
            .bodyToMono(Map.class)
            .block();
        
        return "COMPLETED".equals(status.get("status"));
    });
```

### Reactive Stream Testing

For streaming endpoints:

```java
StepVerifier.create(
    client.post()
        .uri("/api/v1/agent/stream")
        .bodyValue(request)
        .retrieve()
        .bodyToFlux(Map.class)
)
.expectNextCount(5)
.verifyComplete();
```

### Performance Measurement

```java
Instant start = Instant.now();
// ... operation ...
Instant end = Instant.now();
long durationMs = Duration.between(start, end).toMillis();

assertThat(durationMs).isLessThan(5000);
```

### Multipart File Upload

```java
MultipartBodyBuilder builder = new MultipartBodyBuilder();
builder.part("file", new ClassPathResource("test-files/sample.pdf"));
builder.part("userId", "test-user");

client.post()
    .uri("/api/v1/documents/upload")
    .contentType(MediaType.MULTIPART_FORM_DATA)
    .body(BodyInserters.fromMultipartData(builder.build()))
    .retrieve()
    .bodyToMono(Map.class)
    .block();
```

## CI/CD Integration

### Maven Profiles

```xml
<profile>
    <id>integration-tests</id>
    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-failsafe-plugin</artifactId>
                <executions>
                    <execution>
                        <goals>
                            <goal>integration-test</goal>
                            <goal>verify</goal>
                        </goals>
                    </execution>
                </executions>
            </plugin>
        </plugins>
    </build>
</profile>
```

### GitHub Actions

```yaml
- name: Run Integration Tests
  run: |
    docker-compose up -d
    sleep 30  # Wait for services
    cd java/integration-tests
    mvn verify -Pintegration-tests
```

## Troubleshooting

### Service Not Ready

If tests fail with connection errors:

```bash
# Check service status
curl http://localhost:8088/actuator/health
curl http://localhost:8089/actuator/health
curl http://localhost:8090/actuator/health
curl http://localhost:8091/actuator/health

# Check logs
docker logs agent-service
docker logs doc-processing-service
docker logs evaluation-service
docker logs mcp-service
```

### Timeout Issues

Increase timeouts in `application-test.properties`:

```properties
test.timeout.seconds=60
```

Or in specific tests:

```java
.block(Duration.ofSeconds(120))
```

### Database Issues

Testcontainers manages PostgreSQL automatically. If issues persist:

```bash
# Clear Testcontainers state
docker rm -f $(docker ps -aq --filter "label=org.testcontainers")
```

### Performance Test Failures

Performance tests may fail on slower machines. Adjust thresholds:

```java
assertThat(responseTime).isLessThan(10000); // Increase from 5000ms
```

## Best Practices

1. **Use TestDataBuilder**: Consistent test data creation
2. **Wait for Async Operations**: Use Awaitility for polling
3. **Set Appropriate Timeouts**: 30s default, 60s for OCR
4. **Clean Up Resources**: Delete test data after tests
5. **Isolate Tests**: Each test should be independent
6. **Test Realistic Scenarios**: Use real-world data patterns
7. **Measure Performance**: Track response times
8. **Test Error Paths**: Verify error handling
9. **Use Meaningful Names**: Descriptive test method names
10. **Document Complex Tests**: Add comments for multi-step tests

## Performance Benchmarks

Expected performance metrics:

- **Agent Response**: < 5 seconds
- **Document Processing (PDF)**: < 10 seconds
- **Document Processing (OCR)**: < 60 seconds
- **MCP Tool Execution**: < 500ms
- **Evaluation Execution**: < 10 seconds
- **Concurrent Requests**: 50+ simultaneous users
- **Throughput**: 10+ requests/second

## Next Steps

1. Add integration with Testcontainers for all services
2. Implement distributed tracing validation
3. Add more complex E2E scenarios
4. Create performance regression tests
5. Add chaos engineering tests (random failures)
6. Implement contract testing (Pact/Spring Cloud Contract)

## Related Documentation

- [TASK3_AGENT_SERVICE.md](../../agent-service/TASK3_AGENT_SERVICE.md)
- [TASK5_DOCUMENT_PROCESSING.md](../../doc-processing-service/TASK5_DOCUMENT_PROCESSING.md)
- [TASK6_EVALUATION_SERVICE.md](../../evaluation-service/TASK6_EVALUATION_SERVICE.md)
- [TASK7_MCP_SERVICE.md](../../mcp-service/TASK7_MCP_SERVICE.md)
