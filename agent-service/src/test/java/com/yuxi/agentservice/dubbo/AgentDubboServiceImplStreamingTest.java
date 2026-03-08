package com.yuxi.agentservice.dubbo;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.codec.ServerSentEvent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.agentservice.config.LLMConfig;
import com.yuxi.agentservice.registry.AgentRegistry;
import com.yuxi.agentservice.registry.ToolRegistry;
import com.yuxi.agentservice.service.AgentOrchestratorService;
import com.yuxi.api.agent.dto.LLMMessage;
import com.yuxi.api.agent.dto.StreamCompleteResponse;
import com.yuxi.api.agent.dto.StreamCompleteWithRAGRequest;

import reactor.core.publisher.Flux;

@ExtendWith(MockitoExtension.class)
class AgentDubboServiceImplStreamingTest {

    @Mock
    private AgentOrchestratorService orchestratorService;
    @Mock
    private AgentRegistry agentRegistry;
    @Mock
    private ToolRegistry toolRegistry;
    @Mock
    private LLMConfig llmConfig;

    private ObjectMapper objectMapper;
    private AgentDubboServiceImpl service;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service = new AgentDubboServiceImpl(orchestratorService, agentRegistry, toolRegistry, llmConfig, objectMapper);
    }

    @Test
    void streamCompleteWithRag_shouldForwardProviderAndModel_andSerializeEvents() throws Exception {
        StreamCompleteWithRAGRequest request = StreamCompleteWithRAGRequest.builder()
            .provider("siliconflow")
            .model("deepseek-ai/DeepSeek-V3")
            .messages(List.of(LLMMessage.builder().role("user").content("hello").build()))
            .knowledgeBaseIds(List.of("kb-1"))
            .build();

        Flux<ServerSentEvent<Map<String, Object>>> stream = Flux.just(
            ServerSentEvent.<Map<String, Object>>builder().event("message").data(Map.of("type", "data", "content", "你")).build(),
            ServerSentEvent.<Map<String, Object>>builder().event("message").data(Map.of("type", "done", "usage", Map.of("total", 12))).build()
        );

        when(orchestratorService.executeStreamingChat(
            any(String.class),
            eq(0L),
            eq("hello"),
            eq(List.of("kb-1")),
            eq("siliconflow"),
            eq("deepseek-ai/DeepSeek-V3")
        )).thenReturn(stream);

        StreamCompleteResponse response = service.streamCompleteWithRAG(request).get();

        assertNotNull(response);
        assertNotNull(response.getStatus());
        assertEquals(200, response.getStatus().getCode());
        assertTrue(Boolean.TRUE.equals(response.getDone()));
        assertNotNull(response.getChunks());
        assertEquals(2, response.getChunks().size());
        assertTrue(response.getChunks().get(0).contains("\"type\":\"data\""));
        assertTrue(response.getChunks().get(1).contains("\"type\":\"done\""));

        ArgumentCaptor<String> sessionCaptor = ArgumentCaptor.forClass(String.class);
        verify(orchestratorService).executeStreamingChat(
            sessionCaptor.capture(),
            eq(0L),
            eq("hello"),
            eq(List.of("kb-1")),
            eq("siliconflow"),
            eq("deepseek-ai/DeepSeek-V3")
        );
        assertNotNull(sessionCaptor.getValue());
        assertTrue(!sessionCaptor.getValue().isBlank());
    }
}
