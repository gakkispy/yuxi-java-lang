package com.yuxi.agentservice.agent;

import static org.junit.jupiter.api.Assertions.*;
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

import com.yuxi.agentservice.config.DeepContextProperties;
import com.yuxi.agentservice.middleware.SubAgentMiddleware;
import com.yuxi.agentservice.service.deep.DeepGraphOrchestrator;
import com.yuxi.agentservice.state.ChatbotState;
import com.yuxi.agentservice.state.SubAgentState;
import com.yuxi.agentservice.subagent.SubAgentExecutor;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;

@ExtendWith(MockitoExtension.class)
class DeepAgentRoutingSmokeTest {

    @Mock
    private DeepGraphOrchestrator deepGraphOrchestrator;

    @Mock
    private SubAgentExecutor researchExecutor;

    @Mock
    private SubAgentExecutor evaluateExecutor;

    private DeepAgent deepAgent;

    @BeforeEach
    void setUp() {
        when(researchExecutor.getSubAgentId()).thenReturn("research");
        when(evaluateExecutor.getSubAgentId()).thenReturn("evaluate");

        DeepContextProperties deepContextProperties = new DeepContextProperties();
        SubAgentMiddleware subAgentMiddleware = new SubAgentMiddleware(List.of(researchExecutor, evaluateExecutor));
        deepAgent = new DeepAgent(deepGraphOrchestrator, deepContextProperties, subAgentMiddleware);
    }

    @Test
    void smoke_researchRoute_usesResearchSubAgent() {
        AgentExecutionRequest request = AgentExecutionRequest.builder()
            .sessionId("s-research")
            .userId(1L)
            .message("/research 请调研一下 RAG 的最佳实践")
            .knowledgeBaseIds(List.of("kb-1"))
            .build();

        SubAgentState subResult = SubAgentState.builder()
            .taskType("research")
            .output(Map.of("summary", "research-summary"))
            .metadata(Map.of("route", "explicit"))
            .build();
        when(researchExecutor.execute(any(SubAgentState.class), any())).thenReturn(subResult);

        ChatbotState result = deepAgent.execute(request);

        assertNotNull(result);
        assertEquals("research", result.getMetadata().get("sub_agent_type"));
        assertEquals(Boolean.TRUE, result.getMetadata().get("deep_graph_enabled"));
        assertEquals("deep_agent", result.getMetadata().get("agent_graph"));
        assertEquals("research-summary", ((AiMessage) result.getMessages().get(result.getMessages().size() - 1)).text());
        verify(deepGraphOrchestrator, never()).execute(any(AgentExecutionRequest.class));
    }

    @Test
    void smoke_evaluateRoute_usesEvaluateSubAgent() {
        AgentExecutionRequest request = AgentExecutionRequest.builder()
            .sessionId("s-evaluate")
            .userId(2L)
            .message("请给这个回答做质量评估")
            .knowledgeBaseIds(List.of("kb-2"))
            .metadata(Map.of("taskType", "evaluate"))
            .build();

        SubAgentState subResult = SubAgentState.builder()
            .taskType("evaluate")
            .output(Map.of("summary", "evaluate-summary", "overallScore", 92))
            .metadata(Map.of("route", "metadata"))
            .build();
        when(evaluateExecutor.execute(any(SubAgentState.class), any())).thenReturn(subResult);

        ChatbotState result = deepAgent.execute(request);

        assertNotNull(result);
        assertEquals("evaluate", result.getMetadata().get("sub_agent_type"));
        assertEquals(Boolean.TRUE, result.getMetadata().get("deep_graph_enabled"));
        assertEquals("deep_agent", result.getMetadata().get("agent_graph"));
        assertEquals("evaluate-summary", ((AiMessage) result.getMessages().get(result.getMessages().size() - 1)).text());
        verify(deepGraphOrchestrator, never()).execute(any(AgentExecutionRequest.class));
    }

    @Test
    void smoke_fallbackRoute_usesOrchestrator() {
        AgentExecutionRequest request = AgentExecutionRequest.builder()
            .sessionId("s-fallback")
            .userId(3L)
            .message("你好")
            .knowledgeBaseIds(List.of("kb-3"))
            .build();

        ChatbotState orchestratorState = stateWithAssistantMessage("fallback-answer");
        when(deepGraphOrchestrator.execute(any(AgentExecutionRequest.class)))
            .thenReturn(orchestratorState);

        ChatbotState result = deepAgent.execute(request);

        assertNotNull(result);
        assertTrue(result.getMessages().stream().anyMatch(msg -> msg instanceof AiMessage ai && "fallback-answer".equals(ai.text())));
        verify(deepGraphOrchestrator).execute(any(AgentExecutionRequest.class));
    }

    private ChatbotState stateWithAssistantMessage(String text) {
        Map<String, Object> init = new HashMap<>();
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(AiMessage.from(text));
        init.put(ChatbotState.MESSAGES_KEY, messages);
        return new ChatbotState(init);
    }
}
