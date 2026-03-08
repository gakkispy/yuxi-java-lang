package com.yuxi.agentservice.middleware;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.yuxi.agentservice.agent.AgentExecutionRequest;
import com.yuxi.agentservice.state.ChatbotState;
import com.yuxi.agentservice.state.SubAgentState;
import com.yuxi.agentservice.subagent.SubAgentExecutor;

import lombok.extern.slf4j.Slf4j;

/**
 * Sub-agent routing middleware.
 * Priority: explicit user intent > request metadata > heuristic.
 */
@Slf4j
@Component
public class SubAgentMiddleware {

    private final Map<String, SubAgentExecutor> executorsByTask = new LinkedHashMap<>();

    public SubAgentMiddleware(List<SubAgentExecutor> executors) {
        if (executors != null) {
            for (SubAgentExecutor executor : executors) {
                executorsByTask.put(executor.getSubAgentId().toLowerCase(), executor);
            }
        }
        log.info("SubAgentMiddleware initialized with executors: {}", executorsByTask.keySet());
    }

    public Optional<SubAgentState> routeAndExecute(AgentExecutionRequest request, ChatbotState parentState) {
        String taskType = resolveTaskType(request, parentState);
        if (taskType == null) {
            return Optional.empty();
        }

        SubAgentExecutor executor = executorsByTask.get(taskType.toLowerCase());
        if (executor == null) {
            log.warn("No executor found for taskType: {}", taskType);
            return Optional.empty();
        }

        SubAgentState state = SubAgentState.builder()
            .taskType(taskType)
            .input(request != null ? request.getMessage() : null)
            .metadata(request != null && request.getMetadata() != null
                ? new LinkedHashMap<>(request.getMetadata())
                : new LinkedHashMap<>())
            .build();

        try {
            SubAgentState result = executor.execute(state, parentState);
            if (result == null) {
                return Optional.empty();
            }
            return Optional.of(result);
        } catch (Exception ex) {
            log.warn("Sub-agent execution failed for taskType={}: {}", taskType, ex.getMessage());
            return Optional.empty();
        }
    }

    public String resolveTaskType(AgentExecutionRequest request, ChatbotState parentState) {
        String explicit = resolveFromExplicitIntent(request != null ? request.getMessage() : null);
        if (explicit != null) {
            return explicit;
        }

        String fromRequestMetadata = resolveFromMetadata(request != null ? request.getMetadata() : null);
        if (fromRequestMetadata != null) {
            return fromRequestMetadata;
        }

        String fromParentMetadata = resolveFromMetadata(parentState != null ? parentState.getMetadata() : null);
        if (fromParentMetadata != null) {
            return fromParentMetadata;
        }

        return resolveByHeuristic(request != null ? request.getMessage() : null);
    }

    private String resolveFromExplicitIntent(String message) {
        if (message == null) {
            return null;
        }
        String normalized = message.trim().toLowerCase();
        if (normalized.startsWith("/research") || normalized.startsWith("#research") || normalized.startsWith("research:")) {
            return "research";
        }
        if (normalized.startsWith("/evaluate") || normalized.startsWith("#evaluate") || normalized.startsWith("evaluate:")) {
            return "evaluate";
        }
        if (normalized.startsWith("研究:") || normalized.startsWith("评估:")) {
            return normalized.startsWith("研究:") ? "research" : "evaluate";
        }
        return null;
    }

    private String resolveFromMetadata(Map<String, Object> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return null;
        }
        Object raw = metadata.get("taskType");
        if (raw == null) {
            raw = metadata.get("subAgentType");
        }
        if (raw == null) {
            raw = metadata.get("mode");
        }
        if (raw == null) {
            return null;
        }
        String value = String.valueOf(raw).trim().toLowerCase();
        if ("research".equals(value) || "evaluate".equals(value)) {
            return value;
        }
        if ("研究".equals(value)) {
            return "research";
        }
        if ("评估".equals(value)) {
            return "evaluate";
        }
        return null;
    }

    private String resolveByHeuristic(String message) {
        if (message == null || message.isBlank()) {
            return null;
        }
        String normalized = message.toLowerCase();

        if (containsAny(normalized, "评分", "评估", "打分", "evaluate", "score", "rubric", "quality")) {
            return "evaluate";
        }
        if (containsAny(normalized, "研究", "调研", "对比", "分析", "research", "investigate", "compare")) {
            return "research";
        }
        return null;
    }

    private boolean containsAny(String text, String... keys) {
        for (String key : keys) {
            if (text.contains(key)) {
                return true;
            }
        }
        return false;
    }
}
