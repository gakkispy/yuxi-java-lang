package com.yuxi.agentservice.service.deep;

import java.util.ArrayList;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.yuxi.agentservice.agent.AgentExecutionRequest;
import com.yuxi.agentservice.config.DeepContextProperties;
import com.yuxi.agentservice.service.AgentOrchestratorService;
import com.yuxi.agentservice.service.graph.BaseAgentGraphOrchestrator;
import com.yuxi.agentservice.state.ChatbotState;

@Service
public class DeepGraphOrchestrator extends BaseAgentGraphOrchestrator {

    private final DeepContextProperties deepContextProperties;

    public DeepGraphOrchestrator(
            AgentOrchestratorService runtimeEngine,
            DeepContextProperties deepContextProperties) {
        super(runtimeEngine);
        this.deepContextProperties = deepContextProperties;
    }

    @Override
    protected String agentId() {
        return "deep_agent";
    }

    @Override
    protected String resolveSystemPrompt(AgentExecutionRequest request) {
        return firstNonBlank(request.getSystemPrompt(), deepContextProperties.getSystemPrompt());
    }

    @Override
    protected void enrichMetadata(ChatbotState state, AgentExecutionRequest request) {
        state.getMetadata().put("deep_graph_enabled", true);
        state.getMetadata().put("deep_subagents_model", deepContextProperties.getSubagentsModel());
        state.getMetadata().put("summary_token_threshold", deepContextProperties.getSummaryTriggerTokens());
        state.getMetadata().put("summary_retention_ratio", deepContextProperties.getSummaryRetentionRatio());
        state.getMetadata().put("deep_default_subagents", new ArrayList<>(deepContextProperties.getDefaultSubAgents()));
    }

    @Override
    protected Map<String, Object> buildStreamingMetadata(AgentExecutionRequest request) {
        return Map.of(
            "deep_graph_enabled", true,
            "deep_subagents_model", deepContextProperties.getSubagentsModel(),
            "summary_token_threshold", deepContextProperties.getSummaryTriggerTokens(),
            "summary_retention_ratio", deepContextProperties.getSummaryRetentionRatio(),
            "deep_default_subagents", new ArrayList<>(deepContextProperties.getDefaultSubAgents())
        );
    }
}
