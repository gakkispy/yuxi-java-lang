package com.yuxi.agentservice.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.agentservice.config.AgentConfigProperties;

import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class McpGatewayClient {

    private static final String DEFAULT_MCP_PROVIDER = "spring-ai-mcp";

    private final ObjectProvider<SyncMcpToolCallbackProvider> toolCallbackProviderProvider;
    private final AgentConfigProperties agentConfigProperties;
    private final ObjectMapper objectMapper;
    private final Map<String, ToolCallback> callbackCache = new ConcurrentHashMap<>();

    public void connectToServer(String serverUrl) {
        if (serverUrl != null && !serverUrl.isBlank()) {
            log.debug("serverUrl argument is ignored when using spring-ai-starter-mcp-client managed connections: {}", serverUrl);
        }
        refreshCallbackCache();
    }

    public List<McpToolDescriptor> discoverTools(Set<String> selectedMcps) {
        return listEnabledTools(selectedMcps);
    }

    public List<McpToolDescriptor> listEnabledTools(Set<String> selectedMcps) {
        if (!agentConfigProperties.getMcp().isEnabled() || selectedMcps == null || selectedMcps.isEmpty()) {
            return List.of();
        }

        try {
            Map<String, ToolCallback> callbacks = refreshCallbackCache();

            List<McpToolDescriptor> result = new ArrayList<>();

            for (Map.Entry<String, ToolCallback> entry : callbacks.entrySet()) {
                ToolDefinition definition = entry.getValue().getToolDefinition();
                if (definition == null || definition.name() == null || definition.name().isBlank()) {
                    continue;
                }
                result.add(McpToolDescriptor.builder()
                    .name(definition.name())
                    .description(definition.description())
                    .provider(resolveProviderName(definition.name(), selectedMcps))
                    .build());
            }

            log.info("Loaded {} MCP tools via Spring AI ToolCallbackProvider", result.size());
            return result;
        } catch (Exception e) {
            log.warn("Failed to load MCP tools from spring-ai-starter-mcp-client", e);
            return List.of();
        }
    }

    public String executeTool(String toolName, Map<String, Object> input, String sessionId) {
        return invokeTool(toolName, input, sessionId);
    }

    public String invokeTool(String toolName, Map<String, Object> input, String sessionId) {
        try {
            Map<String, ToolCallback> callbacks = refreshCallbackCache();
            if (callbacks.isEmpty()) {
                return "MCP tool execution failed: no Spring AI MCP clients are configured";
            }

            ToolCallback callback = callbacks.get(toolName);
            if (callback == null) {
                return "MCP tool execution failed: tool not found - " + toolName;
            }

            String argumentsJson = objectMapper.writeValueAsString(input != null ? input : Map.of());

            Map<String, Object> context = new HashMap<>();
            if (sessionId != null && !sessionId.isBlank()) {
                context.put("sessionId", sessionId);
            }

            return callback.call(argumentsJson, new ToolContext(context));
        } catch (Exception e) {
            log.error("Failed to execute MCP tool {} via spring-ai-starter-mcp-client", toolName, e);
            return "MCP tool execution failed: " + e.getMessage();
        }
    }

    public void disconnectFromServer() {
        callbackCache.clear();
    }

    private Map<String, ToolCallback> refreshCallbackCache() {
        SyncMcpToolCallbackProvider provider = toolCallbackProviderProvider.getIfAvailable();
        if (provider == null) {
            callbackCache.clear();
            return Map.of();
        }

        ToolCallback[] callbacks = provider.getToolCallbacks();
        Map<String, ToolCallback> local = new HashMap<>();
        if (callbacks != null) {
            for (ToolCallback callback : callbacks) {
                if (callback == null || callback.getToolDefinition() == null) {
                    continue;
                }
                String name = callback.getToolDefinition().name();
                if (name == null || name.isBlank()) {
                    continue;
                }
                local.put(name, callback);
            }
        }

        callbackCache.clear();
        callbackCache.putAll(local);
        return new HashMap<>(callbackCache);
    }

    private String resolveProviderName(String toolName, Set<String> selectedMcps) {
        if (selectedMcps != null) {
            for (String selectedMcp : selectedMcps) {
                if (selectedMcp == null || selectedMcp.isBlank()) {
                    continue;
                }
                String normalized = selectedMcp.trim();
                if (toolName != null && (toolName.startsWith(normalized + "_") || toolName.startsWith(normalized + "-"))) {
                    return normalized;
                }
            }
        }
        return DEFAULT_MCP_PROVIDER;
    }

    @Data
    @Builder
    public static class McpToolDescriptor {
        private String name;
        private String description;
        private String provider;
    }
}
