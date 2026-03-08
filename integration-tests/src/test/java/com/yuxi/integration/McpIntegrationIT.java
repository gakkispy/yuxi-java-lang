package com.yuxi.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.yuxi.integration.base.BaseIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

@DisplayName("MCP Integration Tests")
class McpIntegrationIT extends BaseIntegrationTest {

    @Test
    @DisplayName("Should discover MCP tools")
    void testToolDiscovery() {
        StepVerifier.create(
                        mcpClient.get()
                                .uri("/api/v1/mcp/tools")
                                .retrieve()
                                .bodyToFlux(Map.class)
                                .take(1)
                                .timeout(getTimeout()))
                .expectNextCount(1)
                .verifyComplete();
    }

    @Test
    @DisplayName("Should execute MCP calculator tool")
    void testToolExecution() {
        Map<String, Object> request = new HashMap<>();
        request.put("input", Map.of("expression", "12 * 9"));
        request.put("sessionId", "step10-mcp-001");

        Map<String, Object> response = mcpClient.post()
                .uri("/api/v1/mcp/tools/calculator/execute")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .block(getTimeout());

        assertThat(response).isNotNull();
        assertThat(response).containsKey("executionId");
    }

    @Test
    @DisplayName("Should handle MCP protocol message roundtrip")
    void testProtocolRoundtrip() {
        Map<String, Object> message = new HashMap<>();
        message.put("version", "1.0.0");
        message.put("type", "request");
        message.put("method", "tools/list");
        message.put("id", "step10-mcp-msg-001");
        message.put("params", Map.of());

        Map<String, Object> response = mcpClient.post()
                .uri("/api/v1/mcp/message")
                .bodyValue(message)
                .retrieve()
                .bodyToMono(Map.class)
                .block(getTimeout());

        assertThat(response).isNotNull();
        assertThat(response.get("id")).isEqualTo("step10-mcp-msg-001");
    }
}
