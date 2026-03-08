package com.yuxi.agentservice.service.deep;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.yuxi.agentservice.agent.AgentExecutionRequest;
import com.yuxi.agentservice.config.DeepContextProperties;
import com.yuxi.agentservice.service.AgentOrchestratorService;
import com.yuxi.agentservice.state.ChatbotState;

import reactor.core.publisher.Flux;

@ExtendWith(MockitoExtension.class)
class DeepGraphOrchestratorTest {

    @Mock
    private AgentOrchestratorService runtimeEngine;

    private DeepContextProperties deepContextProperties;
    private DeepGraphOrchestrator orchestrator;

    @BeforeEach
    void setUp() {
        deepContextProperties = new DeepContextProperties();
        orchestrator = new DeepGraphOrchestrator(runtimeEngine, deepContextProperties);
    }

    @Test
    void stream_shouldPropagateDeepContextToRuntimeEngine() {
        AgentExecutionRequest request = AgentExecutionRequest.builder()
            .sessionId("s1")
            .userId(1L)
            .message("msg")
            .knowledgeBaseIds(List.of("kb1"))
            .provider("openai")
            .model("gpt-4o")
            .build();

        when(runtimeEngine.executeStreamingChat(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(Flux.empty());

        orchestrator.stream(request).blockLast();

        verify(runtimeEngine).executeStreamingChat(
            eq("s1"),
            eq(1L),
            eq("msg"),
            eq(List.of("kb1")),
            eq("openai"),
            eq("gpt-4o"),
            eq(deepContextProperties.getSystemPrompt()),
            eq(null),
            eq(null),
            eq("deep_agent"),
            argThat(metadata -> metadata != null
                && Boolean.TRUE.equals(metadata.get("deep_graph_enabled"))
                && deepContextProperties.getSubagentsModel().equals(metadata.get("deep_subagents_model"))),
            eq(null)
        );
    }

    @Test
    void execute_shouldEnrichDeepMetadata() {
        AgentExecutionRequest request = AgentExecutionRequest.builder()
            .sessionId("s2")
            .userId(2L)
            .message("msg")
            .knowledgeBaseIds(List.of("kb2"))
            .build();

        Map<String, Object> initData = new HashMap<>();
        initData.put(ChatbotState.MESSAGES_KEY, new ArrayList<>());
        initData.put(ChatbotState.METADATA_KEY, new HashMap<>());
        ChatbotState state = new ChatbotState(initData);
        when(runtimeEngine.executeChat(any(), any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(state);

        ChatbotState result = orchestrator.execute(request);

        verify(runtimeEngine).executeChat(any(), any(), any(), any(), any(), any(), any(), any(), any());
        org.junit.jupiter.api.Assertions.assertEquals(Boolean.TRUE, result.getMetadata().get("deep_graph_enabled"));
        org.junit.jupiter.api.Assertions.assertEquals("deep_agent", result.getMetadata().get("agent_graph"));
    }
}
