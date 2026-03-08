package com.yuxi.agentservice.service.runtime.node;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.springframework.stereotype.Component;

import com.yuxi.agentservice.middleware.MiddlewareChain;
import com.yuxi.agentservice.middleware.RuntimeMetadataKeys;
import com.yuxi.agentservice.service.LLMService;
import com.yuxi.agentservice.service.runtime.AgentToolRuntime;
import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.response.ChatResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class AgentNodeHandler {

    private static final String METADATA_ENABLED_MCP_TOOL_NAMES = "enabled_mcp_tool_names";

    private final MiddlewareChain middlewareChain;
    private final LLMService llmService;
    private final AgentToolRuntime agentToolRuntime;

    public ChatbotState handle(ChatbotState state) {
        log.info("agentNode - session: {}", state.getSessionId());

        try {
            middlewareChain.executeBeforeModelCall(state);

            AgentToolRuntime.ToolSelection toolSelection = agentToolRuntime.buildToolSpecifications(
                getStringListMetadata(state, RuntimeMetadataKeys.RUNTIME_ENABLED_TOOLS),
                getStringListMetadata(state, RuntimeMetadataKeys.RUNTIME_ENABLED_MCPS)
            );
            state.getMetadata().put(METADATA_ENABLED_MCP_TOOL_NAMES, new ArrayList<>(toolSelection.mcpToolNames()));

            ChatResponse response = llmService.generateWithTools(
                state.getMessages(),
                getStringMetadata(state, RuntimeMetadataKeys.RUNTIME_LLM_PROVIDER),
                getStringMetadata(state, RuntimeMetadataKeys.RUNTIME_LLM_MODEL),
                toolSelection.specifications()
            );

            AiMessage aiMessage = response.aiMessage();
            if (aiMessage.hasToolExecutionRequests()) {
                List<ToolExecutionRequest> toolRequests = aiMessage.toolExecutionRequests();
                log.info("LLM requested {} tool calls", toolRequests.size());
                state.getMessages().add(aiMessage);
                state.setNextAction("tools");
            } else {
                state.getMessages().add(aiMessage);
                state.setNextAction("end");
            }

            middlewareChain.executeAfterModelCall(state, aiMessage.text());
        } catch (Exception e) {
            log.error("Error in agentNode", e);
            state.setError("LLM call failed: " + e.getMessage());
            state.setNextAction("end");
        }

        return state;
    }

    private List<String> getStringListMetadata(ChatbotState state, String key) {
        if (state == null || state.getMetadata() == null) {
            return Collections.emptyList();
        }
        Object value = state.getMetadata().get(key);
        if (!(value instanceof List<?> list)) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>();
        for (Object item : list) {
            if (item != null) {
                result.add(String.valueOf(item));
            }
        }
        return result;
    }

    private String getStringMetadata(ChatbotState state, String key) {
        if (state == null || state.getMetadata() == null) {
            return null;
        }
        Object value = state.getMetadata().get(key);
        return value != null ? String.valueOf(value) : null;
    }
}
