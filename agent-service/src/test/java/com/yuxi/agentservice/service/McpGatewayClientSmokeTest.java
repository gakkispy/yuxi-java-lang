package com.yuxi.agentservice.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.beans.factory.ObjectProvider;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.agentservice.config.AgentConfigProperties;

@ExtendWith(MockitoExtension.class)
class McpGatewayClientSmokeTest {

    @Mock
    private ObjectProvider<SyncMcpToolCallbackProvider> callbackProviderObjectProvider;

    @Mock
    private SyncMcpToolCallbackProvider callbackProvider;

    @Mock
    private ToolCallback toolCallback;

    private McpGatewayClient mcpGatewayClient;

    @BeforeEach
    void setUp() {
        AgentConfigProperties properties = new AgentConfigProperties();
        properties.getMcp().setEnabled(true);
        mcpGatewayClient = new McpGatewayClient(callbackProviderObjectProvider, properties, new ObjectMapper());

        when(callbackProviderObjectProvider.getIfAvailable()).thenReturn(callbackProvider);
        when(callbackProvider.getToolCallbacks()).thenReturn(new ToolCallback[] { toolCallback });
        when(toolCallback.getToolDefinition())
            .thenReturn(ToolDefinition.builder()
                .name("mcp_search")
                .description("search by mcp")
                .inputSchema("{\"type\":\"object\"}")
                .build());
    }

    @Test
    void smoke_discoverTools_returnsMcpToolFromSpringAiProvider() {
        var tools = mcpGatewayClient.discoverTools(Set.of("gateway"));

        assertEquals(1, tools.size());
        assertEquals("mcp_search", tools.getFirst().getName());
        assertEquals("search by mcp", tools.getFirst().getDescription());
        assertFalse(tools.getFirst().getProvider().isBlank());
    }

    @Test
    void smoke_invokeTool_callsSpringAiToolCallback() {
        when(toolCallback.call(anyString(), any(ToolContext.class))).thenReturn("tool-result-ok");

        String output = mcpGatewayClient.invokeTool("mcp_search", Map.of("query", "hello"), "s-1");

        assertEquals("tool-result-ok", output);

        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<ToolContext> contextCaptor = ArgumentCaptor.forClass(ToolContext.class);
        verify(toolCallback).call(payloadCaptor.capture(), contextCaptor.capture());

        assertTrue(payloadCaptor.getValue().contains("query"));
        assertEquals("s-1", contextCaptor.getValue().getContext().get("sessionId"));
    }

    @Test
    void smoke_invokeTool_returnsFriendlyMessageWhenToolMissing() {
        String output = mcpGatewayClient.invokeTool("missing_tool", Map.of(), "s-2");

        assertTrue(output.startsWith("MCP tool execution failed: tool not found"));
    }
}
