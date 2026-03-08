package com.yuxi.integration.agent;

import static org.assertj.core.api.Assertions.assertThat;

import com.yuxi.integration.base.BaseIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

/**
 * Integration tests for Agent Service
 */
@DisplayName("Agent Service Integration Tests")
class AgentServiceIT extends BaseIntegrationTest {
    
    @Test
    @DisplayName("Should execute simple chat agent")
    void testSimpleChatExecution() {
        // Prepare request
        Map<String, Object> request = new HashMap<>();
        request.put("message", "Hello, how are you?");
        request.put("agentId", "simple-chat");
        request.put("sessionId", "test-session-001");
        
        // Execute agent
        StepVerifier.create(
            agentClient.post()
                .uri("/api/v1/agent/execute")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(response -> {
            assertThat(response).containsKey("output");
            assertThat(response.get("output")).isNotNull();
            assertThat(response).containsKey("sessionId");
        })
        .verifyComplete();
    }
    
    @Test
    @DisplayName("Should execute agent with tool call")
    void testAgentWithToolExecution() {
        Map<String, Object> request = new HashMap<>();
        request.put("message", "Calculate 15 * 7");
        request.put("agentId", "tool-agent");
        request.put("sessionId", "test-session-002");
        
        StepVerifier.create(
            agentClient.post()
                .uri("/api/v1/agent/execute")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(response -> {
            assertThat(response).containsKey("output");
            String output = (String) response.get("output");
            assertThat(output).contains("105");
        })
        .verifyComplete();
    }
    
    @Test
    @DisplayName("Should stream agent response")
    void testAgentStreaming() {
        Map<String, Object> request = new HashMap<>();
        request.put("message", "Tell me a story");
        request.put("agentId", "simple-chat");
        request.put("stream", true);
        
        StepVerifier.create(
            agentClient.post()
                .uri("/api/v1/agent/stream")
                .bodyValue(request)
                .retrieve()
                .bodyToFlux(String.class)
                .take(5)
                .timeout(getTimeout())
        )
        .expectNextCount(5)
        .verifyComplete();
    }
    
    @Test
    @DisplayName("Should maintain conversation state")
    void testConversationState() {
        String sessionId = "test-session-003";
        
        // First message
        Map<String, Object> request1 = new HashMap<>();
        request1.put("message", "My name is Alice");
        request1.put("sessionId", sessionId);
        
        agentClient.post()
            .uri("/api/v1/agent/execute")
            .bodyValue(request1)
            .retrieve()
            .bodyToMono(Map.class)
            .block(getTimeout());
        
        // Second message asking about name
        Map<String, Object> request2 = new HashMap<>();
        request2.put("message", "What is my name?");
        request2.put("sessionId", sessionId);
        
        StepVerifier.create(
            agentClient.post()
                .uri("/api/v1/agent/execute")
                .bodyValue(request2)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(response -> {
            String output = (String) response.get("output");
            assertThat(output.toLowerCase()).contains("alice");
        })
        .verifyComplete();
    }
    
    @Test
    @DisplayName("Should get agent state")
    void testGetAgentState() {
        String sessionId = "test-session-004";
        
        StepVerifier.create(
            agentClient.get()
                .uri("/api/v1/agent/state/{sessionId}", sessionId)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(state -> {
            assertThat(state).containsKey("sessionId");
            assertThat(state).containsKey("messages");
        })
        .verifyComplete();
    }
}
