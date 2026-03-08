package com.yuxi.agentservice.agent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Component;

import com.yuxi.agentservice.agent.base.BaseGraphAgent;
import com.yuxi.agentservice.annotation.AgentComponent;
import com.yuxi.agentservice.config.DeepContextProperties;
import com.yuxi.agentservice.middleware.SubAgentMiddleware;
import com.yuxi.agentservice.service.deep.DeepGraphOrchestrator;
import com.yuxi.agentservice.state.ChatbotState;
import com.yuxi.agentservice.state.SubAgentState;
import com.yuxi.api.agent.dto.AgentInfo;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@Component
@RequiredArgsConstructor
@AgentComponent(
    name = "deep_agent",
    description = "Deep research and multi-step reasoning agent",
    capabilities = {"chat", "rag", "tools", "todo", "files"}
)
public class DeepAgent extends BaseGraphAgent implements IAgent {

    private final DeepGraphOrchestrator deepGraphOrchestrator;
    private final DeepContextProperties deepContextProperties;
    private final SubAgentMiddleware subAgentMiddleware;

    @Override
    public AgentInfo getInfo() {
        return buildAgentInfo(
            "deep_agent",
            "Deep Agent",
            "Deep research and multi-step reasoning agent",
            List.of("chat", "rag", "tools", "todo", "files")
        );
    }

    @Override
    public ChatbotState execute(AgentExecutionRequest request) {
        Optional<SubAgentState> subAgentResult = subAgentMiddleware.routeAndExecute(request, null);
        if (subAgentResult.isPresent()) {
            return buildStateFromSubAgentResult(request, subAgentResult.get());
        }

        return deepGraphOrchestrator.execute(request);
    }

    @Override
    public Flux<ServerSentEvent<Map<String, Object>>> stream(AgentExecutionRequest request) {
        Optional<SubAgentState> subAgentResult = subAgentMiddleware.routeAndExecute(request, null);
        if (subAgentResult.isPresent()) {
            ChatbotState state = buildStateFromSubAgentResult(request, subAgentResult.get());
            String response = extractAssistant(state);
            return Flux.just(ServerSentEvent.<Map<String, Object>>builder()
                .event("message")
                .data(Map.of(
                    "status", "finished",
                    "response", response,
                    "meta", state.getMetadata()
                ))
                .build());
        }

        return deepGraphOrchestrator.stream(request);
    }

    private ChatbotState buildStateFromSubAgentResult(AgentExecutionRequest request, SubAgentState result) {
        Map<String, Object> initData = new HashMap<>();
        initData.put(ChatbotState.SESSION_ID_KEY, request.getSessionId());
        initData.put(ChatbotState.USER_ID_KEY, request.getUserId());
        initData.put(ChatbotState.KB_IDS_KEY, request.getKnowledgeBaseIds() != null ? request.getKnowledgeBaseIds() : new ArrayList<>());
        initData.put(ChatbotState.MESSAGES_KEY, new ArrayList<>());
        initData.put(ChatbotState.METADATA_KEY, new HashMap<>());
        initData.put(ChatbotState.COMPLETED_KEY, true);

        ChatbotState state = new ChatbotState(initData);
        if (request.getMessage() != null) {
            state.getMessages().add(UserMessage.from(request.getMessage()));
        }

        String summary = extractSummary(result);
        state.getMessages().add(AiMessage.from(summary));

        state.getMetadata().put("sub_agent_type", result.getTaskType());
        state.getMetadata().put("sub_agent_output", result.getOutput());
        state.getMetadata().put("sub_agent_error", result.getError());
        state.getMetadata().put("agent_graph", "deep_agent");
        state.getMetadata().put("deep_graph_enabled", true);
        state.getMetadata().put("deep_subagents_model", deepContextProperties.getSubagentsModel());
        state.getMetadata().put("summary_token_threshold", deepContextProperties.getSummaryTriggerTokens());
        state.getMetadata().put("summary_retention_ratio", deepContextProperties.getSummaryRetentionRatio());
        state.getMetadata().put("deep_default_subagents", new ArrayList<>(deepContextProperties.getDefaultSubAgents()));
        if (result.getMetadata() != null) {
            state.getMetadata().put("sub_agent_metadata", result.getMetadata());
        }
        return state;
    }

    private String extractSummary(SubAgentState result) {
        if (result == null || result.getOutput() == null) {
            return "子智能体执行完成。";
        }
        Object summary = result.getOutput().get("summary");
        if (summary == null) {
            summary = result.getOutput().get("synthesis");
        }
        if (summary == null) {
            Object critique = result.getOutput().get("critique");
            if (critique instanceof Map<?, ?> critiqueMap) {
                Object critiqueSummary = critiqueMap.get("summary");
                if (critiqueSummary != null) {
                    summary = critiqueSummary;
                }
            }
        }
        return summary != null ? String.valueOf(summary) : "子智能体执行完成。";
    }

    private String extractAssistant(ChatbotState state) {
        if (state == null || state.getMessages() == null || state.getMessages().isEmpty()) {
            return "";
        }
        for (int i = state.getMessages().size() - 1; i >= 0; i--) {
            if (state.getMessages().get(i) instanceof AiMessage aiMessage) {
                return aiMessage.text() == null ? "" : aiMessage.text();
            }
        }
        return "";
    }
}
