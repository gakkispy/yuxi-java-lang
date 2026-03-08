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
class DeepAgentGraphIT {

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
    void shouldUseSubAgentPath_whenTaskTypeResolved() {
        AgentExecutionRequest request = AgentExecutionRequest.builder()
            .sessionId("deep-it-sub")
            .userId(11L)
            .message("/research 给我一个调研总结")
            .knowledgeBaseIds(List.of("kb-deep"))
            .build();

        when(researchExecutor.execute(any(SubAgentState.class), any()))
            .thenReturn(SubAgentState.builder()
                .taskType("research")
                .output(Map.of("summary", "research-it-summary"))
                .build());

        ChatbotState state = deepAgent.execute(request);

        assertEquals("deep_agent", state.getMetadata().get("agent_graph"));
        assertEquals("research", state.getMetadata().get("sub_agent_type"));
        assertTrue(state.getMessages().stream().anyMatch(msg -> msg instanceof AiMessage ai && "research-it-summary".equals(ai.text())));
        verify(deepGraphOrchestrator, never()).execute(any());
    }

    @Test
    void shouldUseDeepGraphFallback_whenNoSubAgentMatched() {
        AgentExecutionRequest request = AgentExecutionRequest.builder()
            .sessionId("deep-it-fallback")
            .userId(12L)
            .message("你好")
            .knowledgeBaseIds(List.of("kb-fallback"))
            .build();

        when(deepGraphOrchestrator.execute(any(AgentExecutionRequest.class)))
            .thenReturn(stateWithAssistantMessage("deep-graph-fallback-answer"));

        ChatbotState state = deepAgent.execute(request);

        assertTrue(state.getMessages().stream().anyMatch(msg -> msg instanceof AiMessage ai && "deep-graph-fallback-answer".equals(ai.text())));
        verify(deepGraphOrchestrator, times(1)).execute(any(AgentExecutionRequest.class));
    }

    private ChatbotState stateWithAssistantMessage(String text) {
        Map<String, Object> init = new HashMap<>();
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(AiMessage.from(text));
        init.put(ChatbotState.MESSAGES_KEY, messages);
        return new ChatbotState(init);
    }
}
