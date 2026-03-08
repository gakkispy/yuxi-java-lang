package com.yuxi.agentservice.service.runtime;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.agentservice.config.AgentConfigProperties;
import com.yuxi.agentservice.service.McpGatewayClient;
import com.yuxi.agentservice.service.McpGatewayClient.McpToolDescriptor;
import com.yuxi.agentservice.state.ChatbotState;
import com.yuxi.agentservice.tools.CalculatorTool;
import com.yuxi.agentservice.tools.DatabaseTool;
import com.yuxi.agentservice.tools.HumanInterruptTool;
import com.yuxi.agentservice.tools.KnowledgeTool;
import com.yuxi.agentservice.tools.SqlReportTool;
import com.yuxi.agentservice.tools.WebSearchTool;

import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.agent.tool.ToolSpecifications;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class AgentToolRuntime {

    private final AgentConfigProperties agentConfigProperties;
    private final KnowledgeTool knowledgeTool;
    private final WebSearchTool webSearchTool;
    private final CalculatorTool calculatorTool;
    private final DatabaseTool databaseTool;
    private final SqlReportTool sqlReportTool;
    private final HumanInterruptTool humanInterruptTool;
    private final McpGatewayClient mcpGatewayClient;
    private final ObjectMapper objectMapper;

    public ToolSelection buildToolSpecifications(List<String> selectedTools, List<String> selectedMcps) {
        List<ToolSpecification> allSpecs = new ArrayList<>();

        if (agentConfigProperties.getTools().isKnowledgeEnabled()) {
            allSpecs.addAll(ToolSpecifications.toolSpecificationsFrom(knowledgeTool));
        }
        if (agentConfigProperties.getTools().isWebSearchEnabled()) {
            allSpecs.addAll(ToolSpecifications.toolSpecificationsFrom(webSearchTool));
        }
        if (agentConfigProperties.getTools().isCalculatorEnabled()) {
            allSpecs.addAll(ToolSpecifications.toolSpecificationsFrom(calculatorTool));
        }
        if (agentConfigProperties.getTools().isDatabaseEnabled()) {
            allSpecs.addAll(ToolSpecifications.toolSpecificationsFrom(databaseTool));
            allSpecs.addAll(ToolSpecifications.toolSpecificationsFrom(sqlReportTool));
        }
        if (agentConfigProperties.getTools().isHumanInterruptEnabled()) {
            allSpecs.addAll(ToolSpecifications.toolSpecificationsFrom(humanInterruptTool));
        }

        List<ToolSpecification> filteredLocalSpecs;
        if (selectedTools == null || selectedTools.isEmpty()) {
            filteredLocalSpecs = allSpecs;
        } else {
            Set<String> selected = new HashSet<>();
            for (String tool : selectedTools) {
                if (tool != null && !tool.isBlank()) {
                    selected.add(tool.trim().toLowerCase());
                }
            }

            filteredLocalSpecs = allSpecs.stream()
                .filter(spec -> selected.contains(spec.name().toLowerCase()))
                .toList();
        }

        List<ToolSpecification> finalSpecs = new ArrayList<>(filteredLocalSpecs);
        List<String> enabledMcpToolNames = new ArrayList<>();

        if (selectedMcps != null && !selectedMcps.isEmpty()) {
            Set<String> selectedMcpSet = selectedMcps.stream()
                .filter(mcp -> mcp != null && !mcp.isBlank())
                .map(String::trim)
                .collect(Collectors.toSet());

            List<McpToolDescriptor> mcpTools = mcpGatewayClient.listEnabledTools(selectedMcpSet);
            for (McpToolDescriptor mcpTool : mcpTools) {
                if (mcpTool.getName() == null || mcpTool.getName().isBlank()) {
                    continue;
                }
                finalSpecs.add(ToolSpecification.builder()
                    .name(mcpTool.getName())
                    .description(mcpTool.getDescription() != null && !mcpTool.getDescription().isBlank()
                        ? mcpTool.getDescription()
                        : "MCP tool from provider " + mcpTool.getProvider())
                    .parameters(JsonObjectSchema.builder().additionalProperties(true).build())
                    .addMetadata("tool_source", "mcp")
                    .addMetadata("mcp_provider", mcpTool.getProvider())
                    .build());
                enabledMcpToolNames.add(mcpTool.getName());
            }
        }

        log.debug("Built {} tool specifications (local={}, mcp={})", finalSpecs.size(), filteredLocalSpecs.size(), enabledMcpToolNames.size());
        return new ToolSelection(finalSpecs, enabledMcpToolNames);
    }

    public String executeTool(
            ChatbotState state,
            String toolName,
            String argumentsJson,
            List<String> enabledMcpToolNames,
            BiConsumer<String, String> onApprovalRequested) {
        try {
            Map<String, Object> args = parseArguments(argumentsJson);

            if (isEnabledMcpTool(enabledMcpToolNames, toolName)) {
                return mcpGatewayClient.executeTool(toolName, args, state.getSessionId());
            }

            return switch (toolName) {
                case "requestApproval" -> {
                    String action = (String) args.getOrDefault("action", "sensitive_operation");
                    String reason = (String) args.getOrDefault("reason", "needs explicit user approval");
                    String result = humanInterruptTool.requestApproval(action, reason);
                    if (onApprovalRequested != null) {
                        onApprovalRequested.accept(action, reason);
                    }
                    yield result;
                }
                case "knowledge_search", "searchKnowledge" -> knowledgeTool.searchKnowledge(
                    (String) args.get("query"),
                    (String) args.getOrDefault("knowledgeBaseIds", "")
                );
                case "web_search", "searchWeb" -> webSearchTool.searchWeb(
                    (String) args.get("query")
                );
                case "calculator", "calculate" -> {
                    if (args.containsKey("operation") || (args.containsKey("a") && args.containsKey("b"))) {
                        yield calculatorTool.calculateOperation(
                            ((Number) args.getOrDefault("a", 0)).doubleValue(),
                            ((Number) args.getOrDefault("b", 0)).doubleValue(),
                            (String) args.getOrDefault("operation", "add")
                        );
                    }
                    yield calculatorTool.calculate((String) args.getOrDefault("expression", ""));
                }
                case "calculateOperation" -> calculatorTool.calculateOperation(
                    ((Number) args.getOrDefault("a", 0)).doubleValue(),
                    ((Number) args.getOrDefault("b", 0)).doubleValue(),
                    (String) args.getOrDefault("operation", "add")
                );
                case "database_query", "queryGraph" -> databaseTool.queryGraph(
                    (String) args.get("naturalLanguageQuery")
                );
                case "find_entity", "findEntity" -> databaseTool.findEntity(
                    (String) args.get("entityName")
                );
                case "mysqlQuery", "mysql_query", "sqlQuery", "sql_query" -> sqlReportTool.mysqlQuery(
                    (String) args.getOrDefault("sql", args.get("query")),
                    toInteger(args.get("timeoutSeconds"), 60),
                    toInteger(args.get("maxRows"), 200)
                );
                case "mysqlListTables", "mysql_list_tables" -> sqlReportTool.mysqlListTables();
                case "mysqlDescribeTable", "mysql_describe_table" -> sqlReportTool.mysqlDescribeTable(
                    (String) args.getOrDefault("tableName", args.get("table_name"))
                );
                default -> {
                    log.warn("Unknown tool: {}, available: searchKnowledge, searchWeb, calculate, queryGraph, findEntity, mysqlQuery", toolName);
                    yield "Unknown tool: " + toolName;
                }
            };
        } catch (Exception e) {
            log.error("Tool execution error for {}", toolName, e);
            return "Tool execution failed: " + e.getMessage();
        }
    }

    private Integer toInteger(Object raw, int defaultValue) {
        if (raw instanceof Number number) {
            return number.intValue();
        }
        if (raw instanceof String text && !text.isBlank()) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private boolean isEnabledMcpTool(List<String> enabledMcpToolNames, String toolName) {
        if (enabledMcpToolNames == null || toolName == null || toolName.isBlank()) {
            return false;
        }
        for (String name : enabledMcpToolNames) {
            if (name != null && toolName.equals(name)) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseArguments(String argumentsJson) {
        try {
            if (argumentsJson == null || argumentsJson.isBlank()) {
                return Map.of();
            }
            return objectMapper.readValue(argumentsJson, Map.class);
        } catch (Exception e) {
            log.error("Failed to parse arguments: {}", argumentsJson, e);
            return Map.of();
        }
    }

    public record ToolSelection(List<ToolSpecification> specifications, List<String> mcpToolNames) {
    }
}
