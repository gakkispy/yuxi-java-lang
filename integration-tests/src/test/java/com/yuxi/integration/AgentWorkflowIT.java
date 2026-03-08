package com.yuxi.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.yuxi.integration.base.BaseIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

@DisplayName("Agent Workflow Integration Tests")
class AgentWorkflowIT extends BaseIntegrationTest {

    @Test
    @DisplayName("Should route requests by agent name")
    void testMultiAgentRouting() {
        Map<String, Object> request = new HashMap<>();
        request.put("message", "请总结今天的工作安排");
        request.put("agentId", "chatbot");
        request.put("sessionId", "step10-routing-001");

        Map<String, Object> response = agentClient.post()
                .uri("/api/v1/agent/execute")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .block(getTimeout());

        assertThat(response).isNotNull();
        assertThat(response.get("output")).isNotNull();
        assertThat(response.get("sessionId")).isEqualTo("step10-routing-001");
    }

    @Test
    @DisplayName("Should execute sub-agent flow")
    void testSubAgentExecution() {
        Map<String, Object> request = new HashMap<>();
        request.put("message", "请调研并评估向量检索方案");
        request.put("agentId", "deep_agent");
        request.put("sessionId", "step10-subagent-001");
        request.put("metadata", Map.of("taskType", "research"));

        Map<String, Object> response = agentClient.post()
                .uri("/api/v1/agent/execute")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .block(getTimeout());

        assertThat(response).isNotNull();
        assertThat(response.get("output")).isNotNull();
    }

    @Test
    @DisplayName("Should load dynamic tools from knowledge base ids")
    void testDynamicToolLoading() {
        Map<String, Object> request = new HashMap<>();
        request.put("message", "请查询知识库中的 Neo4j 相关内容");
        request.put("agentId", "chatbot");
        request.put("sessionId", "step10-tools-001");
        request.put("knowledgeBaseIds", new Long[] {1L});

        Map<String, Object> response = agentClient.post()
                .uri("/api/v1/agent/execute")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .block(getTimeout());

        assertThat(response).isNotNull();
        assertThat(response.get("output")).isNotNull();
    }

    @Test
    @DisplayName("Should stream response token chunks")
    void testStreaming() {
        Map<String, Object> request = new HashMap<>();
        request.put("message", "写一段关于知识图谱的简介");
        request.put("agentId", "chatbot");
        request.put("stream", true);

        StepVerifier.create(
                        agentClient.post()
                                .uri("/api/v1/agent/stream")
                                .bodyValue(request)
                                .retrieve()
                                .bodyToFlux(String.class)
                                .take(2)
                                .timeout(getTimeout()))
                .expectNextCount(2)
                .verifyComplete();
    }

    @Test
    @DisplayName("Should support human-in-the-loop interrupt request")
    void testHumanInTheLoop() {
        Map<String, Object> request = new HashMap<>();
        request.put("message", "执行高风险操作前先征求确认");
        request.put("agentId", "deep_agent");
        request.put("sessionId", "step10-hitl-001");
        request.put("metadata", Map.of("requiresApproval", true));

        Map<String, Object> response = agentClient.post()
                .uri("/api/v1/agent/execute")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .block(getTimeout());

        assertThat(response).isNotNull();
        assertThat(response).containsKey("sessionId");
    }

    @Test
    @DisplayName("Should execute middleware chain with runtime config")
    void testMiddlewareChain() {
        Map<String, Object> request = new HashMap<>();
        request.put("message", "请以简洁风格回答什么是 RAG");
        request.put("agentId", "chatbot");
        request.put("sessionId", "step10-middleware-001");
        request.put("runtimeConfig", Map.of("systemPrompt", "请始终输出简体中文，且不超过120字"));

        Map<String, Object> response = agentClient.post()
                .uri("/api/v1/agent/execute")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .block(getTimeout());

        assertThat(response).isNotNull();
        assertThat(response.get("output")).isNotNull();
    }

    @Test
    @DisplayName("Should keep context window manageable")
    void testContextWindowManagement() {
        String sessionId = "step10-context-001";
        String longMessage = "知识库上下文测试".repeat(300);

        Map<String, Object> firstRequest = new HashMap<>();
        firstRequest.put("message", longMessage);
        firstRequest.put("agentId", "chatbot");
        firstRequest.put("sessionId", sessionId);

        agentClient.post()
                .uri("/api/v1/agent/execute")
                .bodyValue(firstRequest)
                .retrieve()
                .bodyToMono(Map.class)
                .block(getTimeout());

        Map<String, Object> state = agentClient.get()
                .uri("/api/v1/agent/state/{sessionId}", sessionId)
                .retrieve()
                .bodyToMono(Map.class)
                .block(getTimeout());

        assertThat(state).isNotNull();
        assertThat(state.get("sessionId")).isEqualTo(sessionId);
    }
}
