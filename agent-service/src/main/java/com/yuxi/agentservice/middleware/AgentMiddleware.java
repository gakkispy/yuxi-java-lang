package com.yuxi.agentservice.middleware;

import java.util.function.Function;

import com.yuxi.agentservice.state.ChatbotState;

/**
 * Agent middleware contract for wrapping LangGraph4j node execution.
 */
public interface AgentMiddleware {

    /**
     * Hook executed before model-related node invocation.
     */
    default void beforeModelCall(ChatbotState state) {
    }

    /**
     * Hook executed after model-related node invocation.
     */
    default void afterModelCall(ChatbotState state, String response) {
    }

    /**
     * Wrap node execution with middleware hooks.
     */
    default Function<ChatbotState, ChatbotState> wrapNode(Function<ChatbotState, ChatbotState> node) {
        return state -> {
            beforeModelCall(state);
            ChatbotState updatedState = node.apply(state);
            afterModelCall(updatedState, null);
            return updatedState;
        };
    }
}
