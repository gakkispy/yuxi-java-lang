package com.yuxi.integration.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.yuxi.integration.base.BaseIntegrationTest;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.web.reactive.function.BodyInserters;

/**
 * End-to-End Workflow Integration Tests
 * Tests complete workflows across multiple services
 */
@DisplayName("End-to-End Workflow Tests")
class WorkflowIT extends BaseIntegrationTest {
    
    @Test
    @DisplayName("E2E: Document Upload → Processing → Agent Query")
    void testDocumentToAgentWorkflow() {
        // Step 1: Upload document
        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("file", new ClassPathResource("test-files/sample.pdf"));
        builder.part("userId", "test-user");
        
        Map<String, Object> uploadResponse = docProcessingClient.post()
            .uri("/api/v1/documents/upload")
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(builder.build()))
            .retrieve()
            .bodyToMono(Map.class)
            .block(Duration.ofSeconds(60));
        
        assertThat(uploadResponse).isNotNull();
        String jobId = (String) uploadResponse.get("jobId");
        
        // Step 2: Wait for document processing
        await().atMost(Duration.ofSeconds(60))
            .pollInterval(Duration.ofSeconds(3))
            .until(() -> {
                Map<String, Object> status = docProcessingClient.get()
                    .uri("/api/v1/documents/jobs/{jobId}", jobId)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
                
                return "COMPLETED".equals(status.get("status"));
            });
        
        // Step 3: Query agent about the document
        Map<String, Object> agentRequest = new HashMap<>();
        agentRequest.put("message", "Summarize the document");
        agentRequest.put("agentId", "document-qa");
        agentRequest.put("context", Map.of("documentId", jobId));
        
        Map<String, Object> agentResponse = agentClient.post()
            .uri("/api/v1/agent/execute")
            .bodyValue(agentRequest)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        // Verify agent response
        assertThat(agentResponse).isNotNull();
        assertThat(agentResponse).containsKey("output");
        assertThat(agentResponse.get("output")).isNotNull();
    }
    
    @Test
    @DisplayName("E2E: Create Test Case → Execute → Evaluate → Get Report")
    void testEvaluationWorkflow() {
        // Step 1: Create test case
        Map<String, Object> testCase = new HashMap<>();
        testCase.put("name", "E2E Test Case");
        testCase.put("description", "End-to-end test workflow");
        testCase.put("inputText", "What is 10 + 5?");
        testCase.put("expectedOutput", "15");
        testCase.put("agentId", "calculator-agent");
        testCase.put("category", "calculation");
        testCase.put("createdBy", "test-user");
        
        Map<String, Object> createdTestCase = evaluationClient.post()
            .uri("/api/v1/evaluation/testcases")
            .bodyValue(testCase)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        assertThat(createdTestCase).isNotNull();
        String testCaseId = (String) createdTestCase.get("testCaseId");
        
        // Step 2: Execute test case
        Map<String, Object> execution = evaluationClient.post()
            .uri("/api/v1/evaluation/testcases/{id}/execute", testCaseId)
            .header("x-user-id", "test-user")
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        assertThat(execution).isNotNull();
        String executionId = (String) execution.get("executionId");
        
        // Step 3: Wait for evaluation to complete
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
        
        // Step 4: Get evaluation result
        Map<String, Object> result = evaluationClient.get()
            .uri("/api/v1/evaluation/results/{executionId}", executionId)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        assertThat(result).isNotNull();
        assertThat(result).containsKey("passed");
        assertThat(result).containsKey("overallScore");
        
        // Step 5: Get summary
        Map<String, Object> summary = evaluationClient.get()
            .uri("/api/v1/evaluation/results/summary")
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        assertThat(summary).isNotNull();
        assertThat(summary).containsKey("totalTests");
        assertThat((Integer) summary.get("totalTests")).isGreaterThan(0);
    }
    
    @Test
    @DisplayName("E2E: MCP Tool Registration → Discovery → Execution → Agent Use")
    void testMCPToolWorkflow() {
        // Step 1: Register custom MCP tool
        Map<String, Object> tool = new HashMap<>();
        tool.put("name", "weather_lookup");
        tool.put("description", "Get weather information");
        tool.put("version", "1.0.0");
        tool.put("inputSchema", "{\"type\":\"object\",\"properties\":{\"location\":{\"type\":\"string\"}}}");
        tool.put("category", "utility");
        tool.put("provider", "weather-api");
        tool.put("enabled", true);
        
        Map<String, Object> registeredTool = mcpClient.post()
            .uri("/api/v1/mcp/tools")
            .bodyValue(tool)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        assertThat(registeredTool).isNotNull();
        String toolId = (String) registeredTool.get("toolId");
        
        // Step 2: Verify tool is discoverable
        Map<String, Object> discoveredTool = mcpClient.get()
            .uri("/api/v1/mcp/tools/{id}", toolId)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        assertThat(discoveredTool).isNotNull();
        assertThat(discoveredTool.get("name")).isEqualTo("weather_lookup");
        
        // Step 3: Execute tool via MCP
        Map<String, Object> executeRequest = new HashMap<>();
        executeRequest.put("input", Map.of("location", "New York"));
        executeRequest.put("sessionId", "e2e-session-001");
        
        Map<String, Object> mcpExecution = mcpClient.post()
            .uri("/api/v1/mcp/tools/weather_lookup/execute")
            .bodyValue(executeRequest)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        assertThat(mcpExecution).isNotNull();
        assertThat(mcpExecution).containsKey("executionId");
        
        // Step 4: Agent uses MCP tool
        Map<String, Object> agentRequest = new HashMap<>();
        agentRequest.put("message", "What's the weather in New York?");
        agentRequest.put("agentId", "weather-agent");
        agentRequest.put("mcpEnabled", true);
        
        Map<String, Object> agentResponse = agentClient.post()
            .uri("/api/v1/agent/execute")
            .bodyValue(agentRequest)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        assertThat(agentResponse).isNotNull();
        assertThat(agentResponse).containsKey("output");
    }
    
    @Test
    @DisplayName("E2E: Multi-Service Context Sharing")
    void testContextSharingWorkflow() {
        String sessionId = "context-share-session-" + System.currentTimeMillis();
        
        // Step 1: Create context in MCP service
        Map<String, Object> contextRequest = new HashMap<>();
        contextRequest.put("sessionId", sessionId);
        contextRequest.put("contextType", "CONVERSATION");
        Map<String, Object> contextData = new HashMap<>();
        contextData.put("userId", "test-user");
        contextData.put("messages", new java.util.ArrayList<>());
        contextRequest.put("contextData", contextData);
        
        Map<String, Object> mcpContext = mcpClient.post()
            .uri("/api/v1/mcp/contexts")
            .bodyValue(contextRequest)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        assertThat(mcpContext).isNotNull();
        String contextId = (String) mcpContext.get("contextId");
        
        // Step 2: Agent uses shared context
        Map<String, Object> agentRequest = new HashMap<>();
        agentRequest.put("message", "Remember my favorite color is blue");
        agentRequest.put("sessionId", sessionId);
        
        agentClient.post()
            .uri("/api/v1/agent/execute")
            .bodyValue(agentRequest)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        // Step 3: Add message to MCP context
        Map<String, Object> message = new HashMap<>();
        message.put("role", "user");
        message.put("content", "Additional context");
        
        mcpClient.post()
            .uri("/api/v1/mcp/contexts/{id}/messages", contextId)
            .bodyValue(message)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        // Step 4: Verify context is shared
        Map<String, Object> updatedContext = mcpClient.get()
            .uri("/api/v1/mcp/contexts/{id}", contextId)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        assertThat(updatedContext).isNotNull();
        assertThat((Integer) updatedContext.get("messageCount")).isGreaterThan(0);
    }
}
