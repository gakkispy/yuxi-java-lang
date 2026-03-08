package com.yuxi.agentservice.service.runtime.node;

import java.util.Collections;
import java.util.List;

import org.springframework.stereotype.Component;

import com.yuxi.agentservice.service.runtime.AgentInterruptRuntime;
import com.yuxi.agentservice.service.runtime.AgentToolRuntime;
import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class ToolNodeHandler {

    private static final String METADATA_ENABLED_MCP_TOOL_NAMES = "enabled_mcp_tool_names";

    private final AgentToolRuntime agentToolRuntime;
    private final AgentInterruptRuntime agentInterruptRuntime;

    public ChatbotState handle(ChatbotState state) {
        List<ToolExecutionRequest> pendingTools = state.getMessages().stream()
            .filter(m -> m instanceof AiMessage)
            .map(m -> (AiMessage) m)
            .filter(AiMessage::hasToolExecutionRequests)
            .reduce((first, second) -> second)
            .map(AiMessage::toolExecutionRequests)
            .orElse(List.of());

        log.info("toolNode - session: {}, toolCount: {}", state.getSessionId(), pendingTools.size());

        try {
            List<String> enabledMcpToolNames = getEnabledMcpToolNames(state);
            for (ToolExecutionRequest toolCall : pendingTools) {
                try {
                    log.info("Executing tool: {}", toolCall.name());
                    String result = agentToolRuntime.executeTool(
                        state,
                        toolCall.name(),
                        toolCall.arguments(),
                        enabledMcpToolNames,
                        (action, reason) -> agentInterruptRuntime.markPendingInterrupt(state, action, reason)
                    );
                    log.debug("Tool result: {} chars", result.length());

                    state.getMessages().add(ToolExecutionResultMessage.from(
                        toolCall.id(), toolCall.name(), result));
                } catch (Exception e) {
                    log.error("Tool execution failed: {}", toolCall.name(), e);
                    state.getMessages().add(ToolExecutionResultMessage.from(
                        toolCall.id(), toolCall.name(), "Error: " + e.getMessage()));
                }

                if (agentInterruptRuntime.hasPendingInterrupt(state)) {
                    state.setNextAction("end");
                    return state;
                }
            }

            state.setNextAction("agent");
        } catch (Exception e) {
            log.error("Error in toolNode", e);
            state.setError("Tool execution failed: " + e.getMessage());
            state.setNextAction("end");
        }

        return state;
    }

    private List<String> getEnabledMcpToolNames(ChatbotState state) {
        if (state == null || state.getMetadata() == null) {
            return Collections.emptyList();
        }
        Object value = state.getMetadata().get(METADATA_ENABLED_MCP_TOOL_NAMES);
        if (!(value instanceof List<?> list)) {
            return Collections.emptyList();
        }
        return list.stream()
            .filter(item -> item != null)
            .map(String::valueOf)
            .toList();
    }
}
