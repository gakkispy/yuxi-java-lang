package com.yuxi.agentservice.service.runtime.stream;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import org.springframework.stereotype.Component;

import com.yuxi.agentservice.middleware.MiddlewareChain;
import com.yuxi.agentservice.middleware.RuntimeMetadataKeys;
import com.yuxi.agentservice.service.LLMService;
import com.yuxi.agentservice.service.runtime.AgentInterruptRuntime;
import com.yuxi.agentservice.service.runtime.AgentToolRuntime;
import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.model.chat.response.ChatResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class StreamingRoundCoordinator {

    private static final String METADATA_ENABLED_MCP_TOOL_NAMES = "enabled_mcp_tool_names";

    private final LLMService llmService;
    private final MiddlewareChain middlewareChain;
    private final AgentToolRuntime agentToolRuntime;
    private final AgentInterruptRuntime agentInterruptRuntime;

    public StreamingRoundResult runRounds(
            ChatbotState state,
            String sessionId,
            int maxRounds,
            Consumer<Map<String, Object>> emitEvent) {

        ChatResponse lastResponse = null;
        for (int round = 0; round < maxRounds; round++) {
            middlewareChain.executeBeforeModelCall(state);

            AgentToolRuntime.ToolSelection toolSelection = agentToolRuntime.buildToolSpecifications(
                getStringListMetadata(state, RuntimeMetadataKeys.RUNTIME_ENABLED_TOOLS),
                getStringListMetadata(state, RuntimeMetadataKeys.RUNTIME_ENABLED_MCPS)
            );
            state.getMetadata().put(METADATA_ENABLED_MCP_TOOL_NAMES, new ArrayList<>(toolSelection.mcpToolNames()));

            AtomicReference<ChatResponse> responseRef = new AtomicReference<>();
            StringBuilder fullResponse = new StringBuilder();

            llmService.streamResponse(state, toolSelection.specifications(), responseRef::set)
                .doOnNext(token -> {
                    fullResponse.append(token);
                    emitEvent.accept(Map.of(
                        "type", "data",
                        "content", token,
                        "sessionId", sessionId
                    ));
                })
                .blockLast();

            ChatResponse response = responseRef.get();
            lastResponse = response != null ? response : lastResponse;

            AiMessage aiMessage;
            if (response != null && response.aiMessage() != null) {
                aiMessage = response.aiMessage();
            } else {
                aiMessage = AiMessage.from(fullResponse.toString());
            }

            state.getMessages().add(aiMessage);
            middlewareChain.executeAfterModelCall(state, aiMessage.text());

            if (aiMessage.hasToolExecutionRequests()) {
                List<ToolExecutionRequest> toolRequests = aiMessage.toolExecutionRequests();
                for (ToolExecutionRequest request : toolRequests) {
                    Map<String, Object> toolCallEvent = new HashMap<>();
                    toolCallEvent.put("type", "tool_call");
                    toolCallEvent.put("phase", "start");
                    toolCallEvent.put("tool", request.name());
                    toolCallEvent.put("sessionId", sessionId);
                    toolCallEvent.put("arguments", request.arguments());
                    emitEvent.accept(toolCallEvent);
                }

                List<String> enabledMcpToolNames = getStringListMetadata(state, METADATA_ENABLED_MCP_TOOL_NAMES);
                for (ToolExecutionRequest request : toolRequests) {
                    try {
                        String result = agentToolRuntime.executeTool(
                            state,
                            request.name(),
                            request.arguments(),
                            enabledMcpToolNames,
                            (action, reason) -> agentInterruptRuntime.markPendingInterrupt(state, action, reason)
                        );
                        state.getMessages().add(ToolExecutionResultMessage.from(
                            request.id(), request.name(), result
                        ));
                    } catch (Exception toolError) {
                        state.getMessages().add(ToolExecutionResultMessage.from(
                            request.id(), request.name(), "Error: " + toolError.getMessage()
                        ));
                    }
                }

                for (ToolExecutionRequest request : toolRequests) {
                    Map<String, Object> toolCallEvent = new HashMap<>();
                    toolCallEvent.put("type", "tool_call");
                    toolCallEvent.put("phase", "end");
                    toolCallEvent.put("tool", request.name());
                    toolCallEvent.put("sessionId", sessionId);
                    emitEvent.accept(toolCallEvent);
                }

                if (agentInterruptRuntime.hasPendingInterrupt(state)) {
                    emitEvent.accept(agentInterruptRuntime.buildInterruptedEvent(sessionId, state));
                    return new StreamingRoundResult(lastResponse, true);
                }

                if (state.getError() != null) {
                    break;
                }
                continue;
            }

            break;
        }

        return new StreamingRoundResult(lastResponse, false);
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

    public record StreamingRoundResult(ChatResponse lastResponse, boolean interrupted) {
    }
}
