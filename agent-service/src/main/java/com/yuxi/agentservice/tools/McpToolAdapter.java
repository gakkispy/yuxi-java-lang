package com.yuxi.agentservice.tools;

import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.yuxi.agentservice.service.McpGatewayClient;
import com.yuxi.agentservice.service.McpGatewayClient.McpToolDescriptor;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class McpToolAdapter {

    private final McpGatewayClient mcpGatewayClient;

    public DynamicToolDefinition wrapMcpTool(McpToolDescriptor mcpTool) {
        if (mcpTool == null || mcpTool.getName() == null || mcpTool.getName().isBlank()) {
            return null;
        }

        return DynamicToolDefinition.builder()
            .name(mcpTool.getName())
            .description(mcpTool.getDescription() == null ? "MCP tool" : mcpTool.getDescription())
            .parameters(Map.of("input", "MCP tool input payload"))
            .executor(args -> {
                Map<String, Object> output = new HashMap<>();
                output.put("provider", mcpTool.getProvider());
                output.put("toolName", mcpTool.getName());
                output.put("output", execute(mcpTool.getName(), args));
                return output;
            })
            .build();
    }

    public String execute(String toolName, Map<String, Object> args) {
        return mcpGatewayClient.invokeTool(toolName, args, null);
    }
}
