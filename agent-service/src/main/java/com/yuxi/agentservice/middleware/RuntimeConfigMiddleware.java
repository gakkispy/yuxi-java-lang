package com.yuxi.agentservice.middleware;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.yuxi.agentservice.registry.ToolRegistry;
import com.yuxi.agentservice.service.McpGatewayClient;
import com.yuxi.agentservice.service.McpGatewayClient.McpToolDescriptor;
import com.yuxi.agentservice.state.ChatbotState;
import com.yuxi.agentservice.tools.DynamicToolDefinition;
import com.yuxi.agentservice.tools.McpToolAdapter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Runtime config middleware for applying model/tool/prompt overrides from state metadata.
 */
@Slf4j
@Component
@Order(10)
@RequiredArgsConstructor
public class RuntimeConfigMiddleware implements AgentMiddleware {

    private final ToolRegistry toolRegistry;
    private final McpGatewayClient mcpGatewayClient;
    private final McpToolAdapter mcpToolAdapter;

    @Override
    public void beforeModelCall(ChatbotState state) {
        if (state == null) {
            return;
        }

        Map<String, Object> metadata = state.getMetadata();
        if (metadata == null) {
            metadata = new HashMap<>();
            state.data().put(ChatbotState.METADATA_KEY, metadata);
        }

        copyAlias(metadata, "provider", RuntimeMetadataKeys.LLM_PROVIDER);
        copyAlias(metadata, "model", RuntimeMetadataKeys.LLM_MODEL);
        copyAlias(metadata, "prompt", RuntimeMetadataKeys.SYSTEM_PROMPT);
        copyAlias(metadata, "tools", RuntimeMetadataKeys.ENABLED_TOOLS);
        copyAlias(metadata, "mcps", RuntimeMetadataKeys.ENABLED_MCPS);

        metadata.put(RuntimeMetadataKeys.RUNTIME_LLM_PROVIDER,
            normalizeString(metadata.get(RuntimeMetadataKeys.LLM_PROVIDER)));
        metadata.put(RuntimeMetadataKeys.RUNTIME_LLM_MODEL,
            normalizeString(metadata.get(RuntimeMetadataKeys.LLM_MODEL)));
        metadata.put(RuntimeMetadataKeys.RUNTIME_SYSTEM_PROMPT,
            normalizeString(metadata.get(RuntimeMetadataKeys.SYSTEM_PROMPT)));

        List<String> normalizedTools = normalizeList(metadata.get(RuntimeMetadataKeys.ENABLED_TOOLS));
        List<String> normalizedMcps = normalizeList(metadata.get(RuntimeMetadataKeys.ENABLED_MCPS));
        metadata.put(RuntimeMetadataKeys.ENABLED_TOOLS, normalizedTools);
        metadata.put(RuntimeMetadataKeys.ENABLED_MCPS, normalizedMcps);
        metadata.put(RuntimeMetadataKeys.RUNTIME_ENABLED_TOOLS, normalizedTools);
        metadata.put(RuntimeMetadataKeys.RUNTIME_ENABLED_MCPS, normalizedMcps);

        List<String> kbIds = resolveKnowledgeBaseIds(state, metadata);
        toolRegistry.refreshKnowledgeBaseTools(kbIds);
        metadata.put("runtime_kb_tool_count", kbIds.size());

        Set<String> selectedMcps = new LinkedHashSet<>(normalizedMcps);
        List<McpToolDescriptor> mcpTools = mcpGatewayClient.discoverTools(selectedMcps);
        int registeredMcpTools = 0;
        for (McpToolDescriptor descriptor : mcpTools) {
            DynamicToolDefinition dynamicMcpTool = mcpToolAdapter.wrapMcpTool(descriptor);
            if (dynamicMcpTool != null) {
                toolRegistry.registerDynamicTool(dynamicMcpTool);
                registeredMcpTools++;
            }
        }
        metadata.put("runtime_mcp_tool_count", registeredMcpTools);

        log.debug("RuntimeConfigMiddleware applied metadata: provider={}, model={}, tools={}, mcps={}",
            metadata.get(RuntimeMetadataKeys.RUNTIME_LLM_PROVIDER),
            metadata.get(RuntimeMetadataKeys.RUNTIME_LLM_MODEL),
            metadata.get(RuntimeMetadataKeys.RUNTIME_ENABLED_TOOLS),
            metadata.get(RuntimeMetadataKeys.RUNTIME_ENABLED_MCPS));
    }

    @Override
    public void afterModelCall(ChatbotState state, String response) {
        if (state == null || state.getMetadata() == null) {
            return;
        }
        if (response != null) {
            state.getMetadata().put("last_response_length", response.length());
        }
    }

    private void copyAlias(Map<String, Object> metadata, String sourceKey, String targetKey) {
        if (!metadata.containsKey(targetKey) && metadata.containsKey(sourceKey)) {
            metadata.put(targetKey, metadata.get(sourceKey));
        }
    }

    private List<String> normalizeList(Object raw) {
        if (raw == null) {
            return new ArrayList<>();
        }
        if (raw instanceof List<?> list) {
            List<String> normalized = new ArrayList<>();
            for (Object item : list) {
                if (item != null) {
                    String value = String.valueOf(item).trim();
                    if (!value.isEmpty()) {
                        normalized.add(value);
                    }
                }
            }
            return normalized;
        }
        String rawValue = String.valueOf(raw).trim();
        if (rawValue.isEmpty()) {
            return new ArrayList<>();
        }
        String[] parts = rawValue.split(",");
        List<String> normalized = new ArrayList<>();
        for (String part : parts) {
            String value = part.trim();
            if (!value.isEmpty()) {
                normalized.add(value);
            }
        }
        return normalized;
    }

    private String normalizeString(Object raw) {
        if (raw == null) {
            return null;
        }
        String value = String.valueOf(raw).trim();
        return value.isEmpty() ? null : value;
    }

    private List<String> resolveKnowledgeBaseIds(ChatbotState state, Map<String, Object> metadata) {
        List<String> kbIds = new ArrayList<>();
        if (state != null && state.getKnowledgeBaseIds() != null) {
            for (String kbId : state.getKnowledgeBaseIds()) {
                if (kbId != null && !kbId.isBlank()) {
                    kbIds.add(kbId.trim());
                }
            }
        }

        if (!kbIds.isEmpty()) {
            return kbIds;
        }

        Object metadataValue = metadata.get("knowledgeBaseIds");
        if (metadataValue instanceof List<?> list) {
            for (Object item : list) {
                if (item != null) {
                    String value = String.valueOf(item).trim();
                    if (!value.isEmpty()) {
                        kbIds.add(value);
                    }
                }
            }
        } else if (metadataValue != null) {
            String raw = String.valueOf(metadataValue).trim();
            if (!raw.isEmpty()) {
                for (String part : raw.split(",")) {
                    String value = part.trim();
                    if (!value.isEmpty()) {
                        kbIds.add(value);
                    }
                }
            }
        }
        return kbIds;
    }
}
