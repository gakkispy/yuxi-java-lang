package com.yuxi.agentservice.service.graph;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.codec.ServerSentEvent;

import com.yuxi.agentservice.agent.AgentExecutionRequest;
import com.yuxi.agentservice.service.AgentOrchestratorService;
import com.yuxi.agentservice.state.ChatbotState;

import reactor.core.publisher.Flux;

/**
 * Shared runtime wrapper for per-agent graph orchestrators.
 *
 * This class centralizes common runtime capabilities (checkpoint/tool dispatch/
 * interrupt/runtime metadata) by delegating execution to the existing runtime engine,
 * while keeping each agent orchestrator isolated in its own class.
 */
public abstract class BaseAgentGraphOrchestrator {

    private final AgentOrchestratorService runtimeEngine;

    protected BaseAgentGraphOrchestrator(AgentOrchestratorService runtimeEngine) {
        this.runtimeEngine = runtimeEngine;
    }

    public ChatbotState execute(AgentExecutionRequest request) {
        ChatbotState state = runtimeEngine.executeChat(
            request.getSessionId(),
            request.getUserId(),
            request.getMessage(),
            request.getKnowledgeBaseIds(),
            request.getProvider(),
            request.getModel(),
            resolveSystemPrompt(request),
            resolveEnabledTools(request),
            resolveEnabledMcps(request)
        );
        ensureMetadataMap(state);
        state.getMetadata().put("agent_graph", agentId());
        enrichMetadata(state, request);
        return state;
    }

    public Flux<ServerSentEvent<Map<String, Object>>> stream(AgentExecutionRequest request) {
        return runtimeEngine.executeStreamingChat(
            request.getSessionId(),
            request.getUserId(),
            request.getMessage(),
            request.getKnowledgeBaseIds(),
            request.getProvider(),
            request.getModel(),
            resolveSystemPrompt(request),
            resolveEnabledTools(request),
            resolveEnabledMcps(request),
            agentId(),
            buildStreamingMetadata(request),
            request.getAttachments()
        );
    }

    protected abstract String agentId();

    protected String resolveSystemPrompt(AgentExecutionRequest request) {
        return request.getSystemPrompt();
    }

    protected List<String> resolveEnabledTools(AgentExecutionRequest request) {
        return request.getEnabledTools();
    }

    protected List<String> resolveEnabledMcps(AgentExecutionRequest request) {
        return request.getEnabledMcps();
    }

    protected void enrichMetadata(ChatbotState state, AgentExecutionRequest request) {
    }

    protected Map<String, Object> buildStreamingMetadata(AgentExecutionRequest request) {
        return Map.of();
    }

    protected void ensureMetadataMap(ChatbotState state) {
        if (state.getMetadata() == null) {
            state.data().put(ChatbotState.METADATA_KEY, new HashMap<String, Object>());
        }
    }

    protected List<String> mergeUnique(List<String> primary, List<String> fallback) {
        List<String> merged = new ArrayList<>();
        addUnique(merged, fallback);
        addUnique(merged, primary);
        return merged;
    }

    protected String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        if (second != null && !second.isBlank()) {
            return second;
        }
        return null;
    }

    private void addUnique(List<String> target, List<String> source) {
        if (source == null) {
            return;
        }
        for (String value : source) {
            if (value != null && !value.isBlank() && !target.contains(value)) {
                target.add(value);
            }
        }
    }
}
