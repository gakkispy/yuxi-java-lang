package com.yuxi.integration.performance;

import static org.assertj.core.api.Assertions.assertThat;

import com.yuxi.integration.base.BaseIntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

/**
 * Performance and Load Tests
 */
@DisplayName("Performance Tests")
class PerformanceIT extends BaseIntegrationTest {
    
    @Test
    @DisplayName("Load Test: Concurrent Agent Requests")
    void testConcurrentAgentRequests() throws InterruptedException {
        int concurrentRequests = 50;
        CountDownLatch latch = new CountDownLatch(concurrentRequests);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);
        
        Instant start = Instant.now();
        
        for (int i = 0; i < concurrentRequests; i++) {
            final int requestId = i;
            
            Map<String, Object> request = new HashMap<>();
            request.put("message", "Request " + requestId);
            request.put("agentId", "simple-chat");
            request.put("sessionId", "load-test-" + requestId);
            
            agentClient.post()
                .uri("/api/v1/agent/execute")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(Duration.ofSeconds(30))
                .subscribe(
                    response -> {
                        successCount.incrementAndGet();
                        latch.countDown();
                    },
                    error -> {
                        errorCount.incrementAndGet();
                        latch.countDown();
                    }
                );
        }
        
        boolean completed = latch.await(60, TimeUnit.SECONDS);
        Instant end = Instant.now();
        long durationMs = Duration.between(start, end).toMillis();
        
        assertThat(completed).isTrue();
        assertThat(successCount.get()).isGreaterThan((int) (concurrentRequests * 0.9)); // 90% success rate
        
        System.out.println("=== Load Test Results ===");
        System.out.println("Total Requests: " + concurrentRequests);
        System.out.println("Successful: " + successCount.get());
        System.out.println("Failed: " + errorCount.get());
        System.out.println("Duration: " + durationMs + "ms");
        System.out.println("Avg Response Time: " + (durationMs / concurrentRequests) + "ms");
        System.out.println("Requests/sec: " + (concurrentRequests * 1000.0 / durationMs));
    }
    
    @Test
    @DisplayName("Performance Test: Agent Response Time")
    void testAgentResponseTime() {
        Map<String, Object> request = new HashMap<>();
        request.put("message", "Hello");
        request.put("agentId", "simple-chat");
        
        Instant start = Instant.now();
        
        Map<String, Object> response = agentClient.post()
            .uri("/api/v1/agent/execute")
            .bodyValue(request)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        Instant end = Instant.now();
        long responseTimeMs = Duration.between(start, end).toMillis();
        
        assertThat(response).isNotNull();
        assertThat(responseTimeMs).isLessThan(5000); // Should respond within 5 seconds
        
        System.out.println("Agent Response Time: " + responseTimeMs + "ms");
    }
    
    @Test
    @DisplayName("Performance Test: MCP Tool Execution")
    void testMCPToolExecutionPerformance() {
        int iterations = 20;
        long totalTime = 0;
        
        for (int i = 0; i < iterations; i++) {
            Map<String, Object> request = new HashMap<>();
            request.put("input", Map.of("expression", "2 + 2"));
            request.put("sessionId", "perf-test-" + i);
            
            Instant start = Instant.now();
            
            mcpClient.post()
                .uri("/api/v1/mcp/tools/calculator/execute")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .block(getTimeout());
            
            Instant end = Instant.now();
            totalTime += Duration.between(start, end).toMillis();
        }
        
        long avgTime = totalTime / iterations;
        
        assertThat(avgTime).isLessThan(500); // Average should be under 500ms
        
        System.out.println("=== MCP Tool Performance ===");
        System.out.println("Iterations: " + iterations);
        System.out.println("Total Time: " + totalTime + "ms");
        System.out.println("Average Time: " + avgTime + "ms");
        System.out.println("Min Expected: < 500ms");
    }
    
    @Test
    @DisplayName("Stress Test: Rapid Sequential Requests")
    void testRapidSequentialRequests() {
        int requestCount = 100;
        
        Instant start = Instant.now();
        
        StepVerifier.create(
            Flux.range(0, requestCount)
                .flatMap(i -> {
                    Map<String, Object> request = new HashMap<>();
                    request.put("message", "Request " + i);
                    request.put("agentId", "simple-chat");
                    
                    return agentClient.post()
                        .uri("/api/v1/agent/execute")
                        .bodyValue(request)
                        .retrieve()
                        .bodyToMono(Map.class);
                })
                .timeout(Duration.ofMinutes(2))
        )
        .expectNextCount(requestCount)
        .verifyComplete();
        
        Instant end = Instant.now();
        long durationMs = Duration.between(start, end).toMillis();
        
        System.out.println("=== Stress Test Results ===");
        System.out.println("Requests: " + requestCount);
        System.out.println("Duration: " + durationMs + "ms");
        System.out.println("Avg Time per Request: " + (durationMs / requestCount) + "ms");
    }
    
    @Test
    @DisplayName("Performance Test: Evaluation Batch Execution")
    void testEvaluationBatchPerformance() {
        // Create test cases
        String[] testCaseIds = new String[5];
        
        for (int i = 0; i < 5; i++) {
            Map<String, Object> testCase = new HashMap<>();
            testCase.put("name", "Perf test " + i);
            testCase.put("inputText", "Test " + i);
            testCase.put("expectedOutput", "Output " + i);
            testCase.put("createdBy", "perf-test");
            
            Map<String, Object> created = evaluationClient.post()
                .uri("/api/v1/evaluation/testcases")
                .bodyValue(testCase)
                .retrieve()
                .bodyToMono(Map.class)
                .block(getTimeout());
            
            testCaseIds[i] = (String) created.get("testCaseId");
        }
        
        // Batch execute
        Map<String, Object> batchRequest = new HashMap<>();
        batchRequest.put("testCaseIds", testCaseIds);
        
        Instant start = Instant.now();
        
        Long executionCount = evaluationClient.post()
            .uri("/api/v1/evaluation/testcases/batch-execute")
            .header("x-user-id", "perf-test")
            .bodyValue(batchRequest)
            .retrieve()
            .bodyToFlux(Map.class)
            .count()
            .block(Duration.ofMinutes(1));
        
        Instant end = Instant.now();
        long durationMs = Duration.between(start, end).toMillis();
        
        assertThat(executionCount).isEqualTo(5L);
        
        System.out.println("=== Batch Evaluation Performance ===");
        System.out.println("Test Cases: 5");
        System.out.println("Duration: " + durationMs + "ms");
        System.out.println("Avg per Test: " + (durationMs / 5) + "ms");
    }
    
    @Test
    @DisplayName("Memory Test: Large Context Handling")
    void testLargeContextHandling() {
        String sessionId = "large-context-test";
        
        // Create context with large data
        Map<String, Object> contextRequest = new HashMap<>();
        contextRequest.put("sessionId", sessionId);
        contextRequest.put("contextType", "CONVERSATION");
        
        Map<String, Object> largeData = new HashMap<>();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 1000; i++) {
            sb.append("Message ").append(i).append(": This is a long message with lots of content. ");
        }
        largeData.put("messages", sb.toString());
        contextRequest.put("contextData", largeData);
        
        Instant start = Instant.now();
        
        Map<String, Object> context = mcpClient.post()
            .uri("/api/v1/mcp/contexts")
            .bodyValue(contextRequest)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        Instant end = Instant.now();
        long creationTime = Duration.between(start, end).toMillis();
        
        assertThat(context).isNotNull();
        assertThat(creationTime).isLessThan(2000); // Should create within 2 seconds
        
        String contextId = (String) context.get("contextId");
        
        // Retrieve large context
        start = Instant.now();
        
        Map<String, Object> retrieved = mcpClient.get()
            .uri("/api/v1/mcp/contexts/{id}", contextId)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        end = Instant.now();
        long retrievalTime = Duration.between(start, end).toMillis();
        
        assertThat(retrieved).isNotNull();
        assertThat(retrievalTime).isLessThan(1000); // Should retrieve within 1 second
        
        System.out.println("=== Large Context Performance ===");
        System.out.println("Context Size: ~" + ((Long) retrieved.get("sizeBytes") / 1024) + " KB");
        System.out.println("Creation Time: " + creationTime + "ms");
        System.out.println("Retrieval Time: " + retrievalTime + "ms");
    }
}
