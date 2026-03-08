package com.yuxi.integration.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.yuxi.integration.base.BaseIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

/**
 * Integration tests for Evaluation Service
 */
@DisplayName("Evaluation Service Integration Tests")
class EvaluationServiceIT extends BaseIntegrationTest {
    
    @Test
    @DisplayName("Should create test case")
    void testCreateTestCase() {
        Map<String, Object> testCase = new HashMap<>();
        testCase.put("name", "Test greeting response");
        testCase.put("description", "Verify chatbot responds correctly to greetings");
        testCase.put("inputText", "Hello!");
        testCase.put("expectedOutput", "Hi there! How can I help you?");
        testCase.put("agentId", "chatbot-001");
        testCase.put("category", "greeting");
        testCase.put("difficulty", "EASY");
        testCase.put("createdBy", "test-user");
        
        StepVerifier.create(
            evaluationClient.post()
                .uri("/api/v1/evaluation/testcases")
                .bodyValue(testCase)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(response -> {
            assertThat(response).containsKey("testCaseId");
            assertThat(response.get("name")).isEqualTo("Test greeting response");
            assertThat(response.get("enabled")).isEqualTo(true);
        })
        .verifyComplete();
    }
    
    @Test
    @DisplayName("Should execute test case")
    void testExecuteTestCase() {
        // Create test case first
        Map<String, Object> testCase = new HashMap<>();
        testCase.put("name", "Calculate test");
        testCase.put("inputText", "What is 5 + 3?");
        testCase.put("expectedOutput", "The answer is 8");
        testCase.put("agentId", "calculator-agent");
        testCase.put("createdBy", "test-user");
        
        Map<String, Object> created = evaluationClient.post()
            .uri("/api/v1/evaluation/testcases")
            .bodyValue(testCase)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        String testCaseId = (String) created.get("testCaseId");
        
        // Execute test case
        StepVerifier.create(
            evaluationClient.post()
                .uri("/api/v1/evaluation/testcases/{id}/execute", testCaseId)
                .header("x-user-id", "test-user")
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(execution -> {
            assertThat(execution).containsKey("executionId");
            assertThat(execution).containsKey("status");
            assertThat(execution.get("testCaseId")).isEqualTo(testCaseId);
        })
        .verifyComplete();
    }
    
    @Test
    @DisplayName("Should batch execute test cases")
    void testBatchExecution() {
        // Create multiple test cases
        String[] testCaseIds = new String[3];
        for (int i = 0; i < 3; i++) {
            Map<String, Object> testCase = new HashMap<>();
            testCase.put("name", "Batch test " + i);
            testCase.put("inputText", "Test input " + i);
            testCase.put("expectedOutput", "Test output " + i);
            testCase.put("createdBy", "test-user");
            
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
        
        StepVerifier.create(
            evaluationClient.post()
                .uri("/api/v1/evaluation/testcases/batch-execute")
                .header("x-user-id", "test-user")
                .bodyValue(batchRequest)
                .retrieve()
                .bodyToFlux(Map.class)
                .timeout(getTimeout())
        )
        .expectNextCount(3)
        .verifyComplete();
    }
    
    @Test
    @DisplayName("Should get evaluation result")
    void testGetEvaluationResult() {
        // Create and execute test case
        Map<String, Object> testCase = new HashMap<>();
        testCase.put("name", "Result test");
        testCase.put("inputText", "Test");
        testCase.put("expectedOutput", "Expected");
        testCase.put("createdBy", "test-user");
        
        Map<String, Object> created = evaluationClient.post()
            .uri("/api/v1/evaluation/testcases")
            .bodyValue(testCase)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        String testCaseId = (String) created.get("testCaseId");
        
        Map<String, Object> execution = evaluationClient.post()
            .uri("/api/v1/evaluation/testcases/{id}/execute", testCaseId)
            .header("x-user-id", "test-user")
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        String executionId = (String) execution.get("executionId");
        
        // Wait for completion
        await().atMost(getTimeout())
            .pollInterval(java.time.Duration.ofSeconds(1))
            .until(() -> {
                Map<String, Object> status = evaluationClient.get()
                    .uri("/api/v1/evaluation/results/executions/{executionId}", executionId)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
                
                return "COMPLETED".equals(status.get("status"));
            });
        
        // Get result
        StepVerifier.create(
            evaluationClient.get()
                .uri("/api/v1/evaluation/results/{executionId}", executionId)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(result -> {
            assertThat(result).containsKey("resultId");
            assertThat(result).containsKey("passed");
            assertThat(result).containsKey("overallScore");
            assertThat(result.get("executionId")).isEqualTo(executionId);
        })
        .verifyComplete();
    }
    
    @Test
    @DisplayName("Should get evaluation summary")
    void testGetEvaluationSummary() {
        StepVerifier.create(
            evaluationClient.get()
                .uri("/api/v1/evaluation/results/summary")
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(summary -> {
            assertThat(summary).containsKey("totalTests");
            assertThat(summary).containsKey("passedTests");
            assertThat(summary).containsKey("failedTests");
            assertThat(summary).containsKey("passRate");
        })
        .verifyComplete();
    }
}
