package com.yuxi.integration.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import com.yuxi.integration.base.BaseIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

/**
 * Integration tests for MCP Service
 */
@DisplayName("MCP Service Integration Tests")
class MCPServiceIT extends BaseIntegrationTest {
    
    @Test
    @DisplayName("Should get server info")
    void testGetServerInfo() {
        StepVerifier.create(
            mcpClient.get()
                .uri("/api/v1/mcp/info")
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(info -> {
            assertThat(info).containsKey("name");
            assertThat(info).containsKey("version");
            assertThat(info).containsKey("protocolVersion");
            assertThat(info).containsKey("capabilities");
            assertThat(info.get("name")).isEqualTo("Yuxi-Know MCP Server");
        })
        .verifyComplete();
    }
    
    @Test
    @DisplayName("Should register custom tool")
    void testRegisterTool() {
        Map<String, Object> tool = new HashMap<>();
        tool.put("name", "custom_search");
        tool.put("description", "Custom search tool");
        tool.put("version", "1.0.0");
        tool.put("inputSchema", "{\"type\":\"object\",\"properties\":{\"query\":{\"type\":\"string\"}}}");
        tool.put("category", "search");
        tool.put("provider", "custom");
        tool.put("timeoutSeconds", 30);
        tool.put("enabled", true);
        
        StepVerifier.create(
            mcpClient.post()
                .uri("/api/v1/mcp/tools")
                .bodyValue(tool)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(response -> {
            assertThat(response).containsKey("toolId");
            assertThat(response.get("name")).isEqualTo("custom_search");
            assertThat(response.get("enabled")).isEqualTo(true);
        })
        .verifyComplete();
    }
    
    @Test
    @DisplayName("Should list all tools")
    void testListTools() {
        StepVerifier.create(
            mcpClient.get()
                .uri("/api/v1/mcp/tools")
                .retrieve()
                .bodyToFlux(Map.class)
                .timeout(getTimeout())
        )
        .expectNextCount(1)
        .thenCancel()
        .verify();
    }
    
    @Test
    @DisplayName("Should execute built-in calculator tool")
    void testExecuteCalculatorTool() {
        Map<String, Object> request = new HashMap<>();
        Map<String, Object> input = new HashMap<>();
        input.put("expression", "2 + 2");
        request.put("input", input);
        request.put("sessionId", "test-session-mcp-001");
        
        StepVerifier.create(
            mcpClient.post()
                .uri("/api/v1/mcp/tools/calculator/execute")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(execution -> {
            assertThat(execution).containsKey("executionId");
            assertThat(execution).containsKey("status");
            assertThat(execution.get("status")).isIn("PENDING", "RUNNING", "COMPLETED");
        })
        .verifyComplete();
    }
    
    @Test
    @DisplayName("Should handle MCP protocol message")
    void testMCPProtocolMessage() {
        Map<String, Object> message = new HashMap<>();
        message.put("version", "1.0.0");
        message.put("type", "request");
        message.put("method", "tools/list");
        message.put("id", "req-001");
        message.put("params", new HashMap<>());
        
        StepVerifier.create(
            mcpClient.post()
                .uri("/api/v1/mcp/message")
                .bodyValue(message)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(response -> {
            assertThat(response).containsKey("version");
            assertThat(response).containsKey("type");
            assertThat(response).containsKey("id");
            assertThat(response.get("type")).isEqualTo("response");
            assertThat(response.get("id")).isEqualTo("req-001");
        })
        .verifyComplete();
    }
    
    @Test
    @DisplayName("Should create context")
    void testCreateContext() {
        Map<String, Object> request = new HashMap<>();
        request.put("sessionId", "test-session-mcp-002");
        request.put("contextType", "CONVERSATION");
        Map<String, Object> contextData = new HashMap<>();
        contextData.put("messages", new java.util.ArrayList<>());
        request.put("contextData", contextData);
        
        StepVerifier.create(
            mcpClient.post()
                .uri("/api/v1/mcp/contexts")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(context -> {
            assertThat(context).containsKey("contextId");
            assertThat(context.get("sessionId")).isEqualTo("test-session-mcp-002");
            assertThat(context.get("contextType")).isEqualTo("CONVERSATION");
        })
        .verifyComplete();
    }
    
    @Test
    @DisplayName("Should create resource")
    void testCreateResource() {
        Map<String, Object> resource = new HashMap<>();
        resource.put("name", "test-resource");
        resource.put("resourceType", "FILE");
        resource.put("uri", "file:///test/resource.txt");
        resource.put("contentType", "text/plain");
        resource.put("isPublic", false);
        resource.put("createdBy", "test-user");
        
        StepVerifier.create(
            mcpClient.post()
                .uri("/api/v1/mcp/resources")
                .bodyValue(resource)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(response -> {
            assertThat(response).containsKey("resourceId");
            assertThat(response.get("name")).isEqualTo("test-resource");
            assertThat(response.get("resourceType")).isEqualTo("FILE");
        })
        .verifyComplete();
    }
}
