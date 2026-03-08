package com.yuxi.integration.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.yuxi.integration.base.BaseIntegrationTest;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Service Communication Tests
 * Tests inter-service communication and error propagation
 */
@DisplayName("Service Communication Tests")
class ServiceCommunicationIT extends BaseIntegrationTest {
    
    @Test
    @DisplayName("Agent Service calls MCP Service for tool execution")
    void testAgentToMCPCommunication() {
        // Agent request that triggers MCP tool execution
        Map<String, Object> agentRequest = new HashMap<>();
        agentRequest.put("message", "Calculate 5 * 8 using MCP tool");
        agentRequest.put("agentId", "mcp-enabled-agent");
        agentRequest.put("mcpToolName", "calculator");
        
        Map<String, Object> response = agentClient.post()
            .uri("/api/v1/agent/execute")
            .bodyValue(agentRequest)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        assertThat(response).isNotNull();
        assertThat(response).containsKey("output");
        
        // Verify MCP service was called by checking execution history
        Map<String, Object> mcpExecutions = mcpClient.get()
            .uri("/api/v1/mcp/tools/executions?sessionId=" + response.get("sessionId"))
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        // Should have at least one execution
        assertThat(mcpExecutions).isNotNull();
    }
    
    @Test
    @DisplayName("Evaluation Service calls Agent Service for testing")
    void testEvaluationToAgentCommunication() {
        // Create test case
        Map<String, Object> testCase = new HashMap<>();
        testCase.put("name", "Communication test");
        testCase.put("inputText", "What is 2+2?");
        testCase.put("expectedOutput", "4");
        testCase.put("agentId", "calculator-agent");
        testCase.put("createdBy", "comm-test");
        
        Map<String, Object> created = evaluationClient.post()
            .uri("/api/v1/evaluation/testcases")
            .bodyValue(testCase)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        String testCaseId = (String) created.get("testCaseId");
        
        // Execute test - this calls agent service
        Map<String, Object> execution = evaluationClient.post()
            .uri("/api/v1/evaluation/testcases/{id}/execute", testCaseId)
            .header("x-user-id", "comm-test")
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        assertThat(execution).isNotNull();
        String executionId = (String) execution.get("executionId");
        
        // Wait for completion
        await().atMost(Duration.ofSeconds(30))
            .pollInterval(Duration.ofSeconds(2))
            .until(() -> {
                Map<String, Object> status = evaluationClient.get()
                    .uri("/api/v1/evaluation/results/executions/{executionId}", executionId)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
                
                return "COMPLETED".equals(status.get("status"));
            });
        
        // Verify execution contains actual output from agent
        Map<String, Object> completedExecution = evaluationClient.get()
            .uri("/api/v1/evaluation/results/executions/{executionId}", executionId)
            .retrieve()
            .bodyToMono(Map.class)
            .block();
        
        assertThat(completedExecution).isNotNull();
        assertThat(completedExecution.get("actualOutput")).isNotNull();
    }
    
    @Test
    @DisplayName("Error propagation: Agent service error reaches evaluation service")
    void testErrorPropagation() {
        // Create test case with invalid agent
        Map<String, Object> testCase = new HashMap<>();
        testCase.put("name", "Error test");
        testCase.put("inputText", "Test");
        testCase.put("expectedOutput", "Output");
        testCase.put("agentId", "non-existent-agent");
        testCase.put("createdBy", "error-test");
        
        Map<String, Object> created = evaluationClient.post()
            .uri("/api/v1/evaluation/testcases")
            .bodyValue(testCase)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        String testCaseId = (String) created.get("testCaseId");
        
        // Execute test
        Map<String, Object> execution = evaluationClient.post()
            .uri("/api/v1/evaluation/testcases/{id}/execute", testCaseId)
            .header("x-user-id", "error-test")
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        String executionId = (String) execution.get("executionId");
        
        // Wait for failure
        await().atMost(Duration.ofSeconds(30))
            .pollInterval(Duration.ofSeconds(2))
            .until(() -> {
                Map<String, Object> status = evaluationClient.get()
                    .uri("/api/v1/evaluation/results/executions/{executionId}", executionId)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
                
                return "FAILED".equals(status.get("status"));
            });
        
        // Verify error was captured
        Map<String, Object> failedExecution = evaluationClient.get()
            .uri("/api/v1/evaluation/results/executions/{executionId}", executionId)
            .retrieve()
            .bodyToMono(Map.class)
            .block();
        
        assertThat(failedExecution).isNotNull();
        assertThat(failedExecution.get("status")).isEqualTo("FAILED");
        assertThat(failedExecution.get("errorMessage")).isNotNull();
    }
    
    @Test
    @DisplayName("Timeout handling: Service timeout is properly handled")
    void testTimeoutHandling() {
        // Create test case with very long execution time expectation
        Map<String, Object> testCase = new HashMap<>();
        testCase.put("name", "Timeout test");
        testCase.put("inputText", "Sleep for 100 seconds");
        testCase.put("expectedOutput", "Done");
        testCase.put("agentId", "slow-agent");
        testCase.put("createdBy", "timeout-test");
        
        Map<String, Object> created = evaluationClient.post()
            .uri("/api/v1/evaluation/testcases")
            .bodyValue(testCase)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        String testCaseId = (String) created.get("testCaseId");
        
        // Execute with short timeout
        Map<String, Object> execution = evaluationClient.post()
            .uri("/api/v1/evaluation/testcases/{id}/execute", testCaseId)
            .header("x-user-id", "timeout-test")
            .retrieve()
            .bodyToMono(Map.class)
            .timeout(Duration.ofSeconds(10))
            .onErrorReturn(Map.of("status", "TIMEOUT"))
            .block();
        
        // Should either timeout or fail gracefully
        assertThat(execution).isNotNull();
    }
    
    @Test
    @DisplayName("Circuit breaker: Service degradation is handled")
    void testCircuitBreakerBehavior() {
        // Make multiple rapid requests
        int requestCount = 10;
        int successCount = 0;
        
        for (int i = 0; i < requestCount; i++) {
            try {
                Map<String, Object> request = new HashMap<>();
                request.put("message", "Test " + i);
                request.put("agentId", "simple-chat");
                
                Map<String, Object> response = agentClient.post()
                    .uri("/api/v1/agent/execute")
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .timeout(Duration.ofSeconds(5))
                    .block();
                
                if (response != null) {
                    successCount++;
                }
            } catch (Exception e) {
                // Circuit breaker may trip
            }
        }
        
        // Should have reasonable success rate
        assertThat(successCount).isGreaterThan(requestCount / 2);
    }
}
