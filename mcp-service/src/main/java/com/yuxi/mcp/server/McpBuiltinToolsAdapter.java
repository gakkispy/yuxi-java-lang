package com.yuxi.mcp.server;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.springaicommunity.mcp.annotation.McpTool;
import org.springaicommunity.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.mcp.domain.MCPToolExecution;
import com.yuxi.mcp.service.ToolExecutionService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class McpBuiltinToolsAdapter {

    private static final Duration TOOL_EXECUTION_TIMEOUT = Duration.ofSeconds(90);

    private final ToolExecutionService toolExecutionService;
    private final ObjectMapper objectMapper;

    @McpTool(name = "calculator", description = "Perform mathematical calculations")
    public Map<String, Object> calculator(
        @McpToolParam(required = true, description = "Math expression to evaluate") String expression,
        @McpToolParam(required = false, description = "Optional session id") String sessionId
    ) {
        return executeTool("calculator", Map.of("expression", expression), sessionId);
    }

    @McpTool(name = "search", description = "Search knowledge base with query and optional dbId")
    public Map<String, Object> search(
        @McpToolParam(required = true, description = "Search query") String query,
        @McpToolParam(required = false, description = "Optional result limit") Integer limit,
        @McpToolParam(required = false, description = "Optional knowledge database id") String dbId,
        @McpToolParam(required = false, description = "Optional session id") String sessionId
    ) {
        Map<String, Object> input = new HashMap<>();
        input.put("query", query);
        if (limit != null) {
            input.put("limit", limit);
        }
        if (dbId != null && !dbId.isBlank()) {
            input.put("dbId", dbId);
        }
        return executeTool("search", input, sessionId);
    }

    @McpTool(name = "file_read", description = "Read file content from allowed paths")
    public Map<String, Object> fileRead(
        @McpToolParam(required = true, description = "Absolute or relative file path") String path,
        @McpToolParam(required = false, description = "Optional session id") String sessionId
    ) {
        return executeTool("file_read", Map.of("path", path), sessionId);
    }

    @McpTool(name = "http_request", description = "Make HTTP requests with guardrails")
    public Map<String, Object> httpRequest(
        @McpToolParam(required = true, description = "HTTP URL") String url,
        @McpToolParam(required = false, description = "HTTP method, default GET") String method,
        @McpToolParam(required = false, description = "Optional request body") String body,
        @McpToolParam(required = false, description = "Optional HTTP headers") Map<String, Object> headers,
        @McpToolParam(required = false, description = "Optional session id") String sessionId
    ) {
        Map<String, Object> input = new HashMap<>();
        input.put("url", url);
        if (method != null && !method.isBlank()) {
            input.put("method", method);
        }
        if (body != null) {
            input.put("body", body);
        }
        if (headers != null && !headers.isEmpty()) {
            input.put("headers", headers);
        }
        return executeTool("http_request", input, sessionId);
    }

    private Map<String, Object> executeTool(String toolName, Map<String, Object> input, String sessionId) {
        String resolvedSession = (sessionId != null && !sessionId.isBlank()) ? sessionId : "mcp-" + UUID.randomUUID();

        MCPToolExecution execution = toolExecutionService.executeTool(toolName, input, resolvedSession)
            .blockOptional(TOOL_EXECUTION_TIMEOUT)
            .orElseThrow(() -> new IllegalStateException("Tool execution returned empty result: " + toolName));

        if (execution.getStatus() != null && execution.getStatus().equalsIgnoreCase("FAILED")) {
            throw new IllegalStateException("Tool execution failed: " + execution.getErrorMessage());
        }

        String outputData = execution.getOutputData() != null ? execution.getOutputData().asString() : null;
        if (outputData == null || outputData.isBlank()) {
            return Map.of();
        }

        try {
            return objectMapper.readValue(outputData, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("Failed to parse tool output JSON for {}, returning raw payload", toolName, e);
            return Map.of("raw", outputData);
        }
    }
}
