package com.yuxi.agentservice.dubbo;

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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.agentservice.agent.AgentExecutionRequest;
import com.yuxi.agentservice.agent.IAgent;
import com.yuxi.agentservice.config.LLMConfig;
import com.yuxi.agentservice.registry.AgentRegistry;
import com.yuxi.agentservice.registry.ToolRegistry;
import com.yuxi.agentservice.service.AgentOrchestratorService;
import com.yuxi.agentservice.state.ChatbotState;
import com.yuxi.api.agent.dto.ExecuteAgentSyncRequest;
import com.yuxi.api.agent.dto.ExecuteAgentSyncResponse;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;

@ExtendWith(MockitoExtension.class)
class AgentDubboServiceImplExecuteSyncTest {

    @Mock
    private AgentOrchestratorService orchestratorService;
    @Mock
    private AgentRegistry agentRegistry;
    @Mock
    private IAgent chatbotAgent;
    @Mock
    private ToolRegistry toolRegistry;
    @Mock
    private LLMConfig llmConfig;
    @Mock
    private ObjectMapper objectMapper;

    private AgentDubboServiceImpl service;
    private ArgumentCaptor<AgentExecutionRequest> requestCaptor;

    @BeforeEach
    void setUp() {
        service = new AgentDubboServiceImpl(orchestratorService, agentRegistry, toolRegistry, llmConfig, objectMapper);
        requestCaptor = ArgumentCaptor.forClass(AgentExecutionRequest.class);
        when(agentRegistry.getAgent("chatbot")).thenReturn(java.util.Optional.of(chatbotAgent));
    }

    @Test
    void executeAgentSync_usesProvidedSessionAndUserId() {
        ExecuteAgentSyncRequest request = ExecuteAgentSyncRequest.builder()
            .agentId("chatbot")
            .sessionId("session-123")
            .userId(42)
            .provider("openai")
            .model("gpt-4o")
            .systemPrompt("custom prompt")
            .tools(List.of("searchWeb"))
            .mcps(List.of("mcpA"))
            .message("hello")
            .knowledgeBaseIds(List.of("kb-1"))
            .build();

        when(chatbotAgent.execute(any(AgentExecutionRequest.class))).thenReturn(stateWithAssistantMessage("answer-1"));

        ExecuteAgentSyncResponse response = service.executeAgentSync(request);

        assertNotNull(response);
        assertNotNull(response.getStatus());
        assertEquals(200, response.getStatus().getCode());
        assertEquals("answer-1", response.getMessage());
        verify(chatbotAgent).execute(requestCaptor.capture());
        AgentExecutionRequest forwarded = requestCaptor.getValue();
        assertEquals("session-123", forwarded.getSessionId());
        assertEquals(42L, forwarded.getUserId());
        assertEquals("hello", forwarded.getMessage());
        assertEquals(List.of("kb-1"), forwarded.getKnowledgeBaseIds());
        assertEquals("openai", forwarded.getProvider());
        assertEquals("gpt-4o", forwarded.getModel());
        assertEquals("custom prompt", forwarded.getSystemPrompt());
        assertEquals(List.of("searchWeb"), forwarded.getEnabledTools());
        assertEquals(List.of("mcpA"), forwarded.getEnabledMcps());
    }

    @Test
    void executeAgentSync_generatesSessionWhenMissing_andFallsBackUserFromContext() {
        ExecuteAgentSyncRequest request = ExecuteAgentSyncRequest.builder()
            .agentId("chatbot")
            .message("hello")
            .knowledgeBaseIds(List.of())
            .build();

        when(chatbotAgent.execute(any(AgentExecutionRequest.class))).thenReturn(stateWithAssistantMessage("answer-2"));

        ExecuteAgentSyncResponse response = service.executeAgentSync(request);

        assertNotNull(response);
        assertNotNull(response.getStatus());
        assertEquals(200, response.getStatus().getCode());
        assertEquals("answer-2", response.getMessage());
        assertTrue(response.getMessage().startsWith("answer-"));
        verify(chatbotAgent).execute(requestCaptor.capture());
        AgentExecutionRequest forwarded = requestCaptor.getValue();
        assertNotNull(forwarded.getSessionId());
        assertFalse(forwarded.getSessionId().isBlank());
        assertEquals(0L, forwarded.getUserId());
    }

    @Test
    void executeAgentSync_usesModelNameWhenModelMissing() {
        ExecuteAgentSyncRequest request = ExecuteAgentSyncRequest.builder()
            .agentId("chatbot")
            .sessionId("session-456")
            .userId(7)
            .provider("siliconflow")
            .modelName("qwen-max")
            .message("hello")
            .knowledgeBaseIds(List.of("kb-2"))
            .build();

        when(chatbotAgent.execute(any(AgentExecutionRequest.class))).thenReturn(stateWithAssistantMessage("answer-3"));

        ExecuteAgentSyncResponse response = service.executeAgentSync(request);

        assertNotNull(response);
        assertNotNull(response.getStatus());
        assertEquals(200, response.getStatus().getCode());
        assertEquals("answer-3", response.getMessage());
        verify(chatbotAgent).execute(requestCaptor.capture());
        AgentExecutionRequest forwarded = requestCaptor.getValue();
        assertEquals("session-456", forwarded.getSessionId());
        assertEquals(7L, forwarded.getUserId());
        assertEquals("siliconflow", forwarded.getProvider());
        assertEquals("qwen-max", forwarded.getModel());
    }

    private ChatbotState stateWithAssistantMessage(String text) {
        Map<String, Object> init = new HashMap<>();
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(AiMessage.from(text));
        init.put(ChatbotState.MESSAGES_KEY, messages);
        return new ChatbotState(init);
    }
}
