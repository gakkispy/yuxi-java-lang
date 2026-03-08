package com.yuxi.agentservice.registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javax.annotation.PostConstruct;

import org.springframework.stereotype.Component;

import com.yuxi.agentservice.tools.CalculatorTool;
import com.yuxi.agentservice.tools.DatabaseTool;
import com.yuxi.agentservice.tools.DynamicToolDefinition;
import com.yuxi.agentservice.tools.KnowledgeBaseToolFactory;
import com.yuxi.agentservice.tools.KnowledgeGraphTool;
import com.yuxi.agentservice.tools.KnowledgeTool;
import com.yuxi.agentservice.tools.SqlReportTool;
import com.yuxi.agentservice.tools.WebSearchTool;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Tool Registry - Centralized tool management
 * 
 * Manages available tools and their metadata
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ToolRegistry {
    
    private final KnowledgeTool knowledgeTool;
    private final KnowledgeGraphTool knowledgeGraphTool;
    private final KnowledgeBaseToolFactory knowledgeBaseToolFactory;
    private final WebSearchTool webSearchTool;
    private final CalculatorTool calculatorTool;
    private final DatabaseTool databaseTool;
    private final SqlReportTool sqlReportTool;
    
    private final Map<String, Object> tools = new LinkedHashMap<>();
    private final Map<String, Map<String, Object>> toolMetadatas = new LinkedHashMap<>();
    private final Map<String, DynamicToolDefinition.ToolExecutor> executors = new LinkedHashMap<>();
    private final Set<String> dynamicToolNames = new LinkedHashSet<>();
    
    /**
     * Initialize tool registry
     */
    @PostConstruct
    public void init() {
        log.info("Initializing tool registry");

        registerBuiltInTool(
            "knowledge_search",
            knowledgeTool,
            knowledgeTool.getMetadata(),
            args -> {
                String query = (String) args.get("query");
                String kbId = (String) args.get("knowledgeBaseId");
                int topK = args.containsKey("topK") ? ((Number) args.get("topK")).intValue() : 5;
                return knowledgeTool.search(query, kbId, topK);
            }
        );

        registerBuiltInTool(
            "knowledge_graph_query",
            knowledgeGraphTool,
            knowledgeGraphTool.getMetadata(),
            args -> knowledgeGraphTool.query(
                (String) args.get("query"),
                (String) args.get("knowledgeBaseId")
            )
        );

        registerBuiltInTool(
            "web_search",
            webSearchTool,
            webSearchTool.getMetadata(),
            args -> {
                String searchQuery = (String) args.get("query");
                int maxResults = args.containsKey("maxResults") ? ((Number) args.get("maxResults")).intValue() : 5;
                return webSearchTool.search(searchQuery, maxResults);
            }
        );

        registerBuiltInTool(
            "calculator",
            calculatorTool,
            calculatorTool.getMetadata(),
            args -> {
                Map<String, Object> result = new LinkedHashMap<>();
                String expression = (String) args.get("expression");
                result.put("output", calculatorTool.calculate(expression));
                return result;
            }
        );

        registerBuiltInTool(
            "database_query",
            databaseTool,
            databaseTool.getMetadata(),
            args -> {
                String sql = (String) args.get("query");
                int maxRows = args.containsKey("maxRows") ? ((Number) args.get("maxRows")).intValue() : 100;
                return databaseTool.query(sql, maxRows);
            }
        );

        registerBuiltInTool(
            "sql_report_query",
            sqlReportTool,
            sqlReportTool.getMetadata(),
            args -> {
                String sql = (String) args.getOrDefault("sql", args.get("query"));
                Integer timeoutSeconds = args.containsKey("timeoutSeconds") ? ((Number) args.get("timeoutSeconds")).intValue() : null;
                Integer maxRows = args.containsKey("maxRows") ? ((Number) args.get("maxRows")).intValue() : null;
                return sqlReportTool.query(sql, timeoutSeconds, maxRows);
            }
        );
    }
    
    /**
     * Get all available tools
     */
    public List<Map<String, Object>> getAllTools() {
        return new ArrayList<>(toolMetadatas.values());
    }
    
    /**
     * Get tool by name
     */
    public Optional<Object> getTool(String toolName) {
        return Optional.ofNullable(tools.get(toolName));
    }

    public synchronized void registerDynamicTool(DynamicToolDefinition tool) {
        if (tool == null || tool.getName() == null || tool.getName().isBlank() || tool.getExecutor() == null) {
            return;
        }

        String name = tool.getName().trim();
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("id", name);
        metadata.put("name", name);
        metadata.put("description", tool.getDescription() == null ? "" : tool.getDescription());
        metadata.put("parameters", tool.getParameters() == null ? Collections.emptyMap() : tool.getParameters());
        metadata.put("dynamic", true);
        metadata.put("source", "knowledge_base_runtime");

        tools.put(name, tool);
        toolMetadatas.put(name, metadata);
        executors.put(name, tool.getExecutor());
        dynamicToolNames.add(name);
    }

    public synchronized void unregisterTool(String toolName) {
        if (toolName == null || toolName.isBlank()) {
            return;
        }
        String normalized = toolName.trim();
        tools.remove(normalized);
        toolMetadatas.remove(normalized);
        executors.remove(normalized);
        dynamicToolNames.remove(normalized);
    }

    public synchronized void refreshKnowledgeBaseTools(List<String> kbIds) {
        if (!dynamicToolNames.isEmpty()) {
            List<String> previousDynamic = new ArrayList<>(dynamicToolNames);
            for (String dynamicName : previousDynamic) {
                unregisterTool(dynamicName);
            }
        }

        if (kbIds == null || kbIds.isEmpty()) {
            return;
        }

        List<DynamicToolDefinition> generatedTools = knowledgeBaseToolFactory.createToolsForKnowledgeBases(kbIds);
        for (DynamicToolDefinition generatedTool : generatedTools) {
            registerDynamicTool(generatedTool);
        }
        log.debug("Refreshed {} dynamic KB tools for kbIds={}", generatedTools.size(), kbIds);
    }
    
    /**
     * Execute tool by name
     */
    public Map<String, Object> executeTool(String toolName, Map<String, Object> args) {
        log.info("Executing tool: {} with args: {}", toolName, args);

        Map<String, Object> safeArgs = args == null ? Collections.emptyMap() : args;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("toolName", toolName);
        result.put("success", false);

        try {
            DynamicToolDefinition.ToolExecutor executor = executors.get(toolName);
            if (executor == null) {
                result.put("error", "Unknown tool: " + toolName);
            } else {
                result.putAll(executor.execute(safeArgs));
                result.put("success", true);
            }
        } catch (Exception e) {
            log.error("Error executing tool: {}", toolName, e);
            result.put("error", e.getMessage());
        }

        return result;
    }

    private void registerBuiltInTool(
        String name,
        Object toolBean,
        Map<String, Object> metadata,
        DynamicToolDefinition.ToolExecutor executor
    ) {
        tools.put(name, toolBean);
        toolMetadatas.put(name, metadata);
        executors.put(name, executor);
    }
}
