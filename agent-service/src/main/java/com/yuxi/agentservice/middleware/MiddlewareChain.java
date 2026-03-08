package com.yuxi.agentservice.middleware;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import org.springframework.stereotype.Component;

import com.yuxi.agentservice.state.ChatbotState;

import lombok.extern.slf4j.Slf4j;

/**
 * Composable middleware chain for agent model calls.
 */
@Slf4j
@Component
public class MiddlewareChain {

    private final List<AgentMiddleware> middlewares;

    public MiddlewareChain(List<AgentMiddleware> middlewares) {
        this.middlewares = middlewares == null ? new ArrayList<>() : new ArrayList<>(middlewares);
        log.info("Initialized middleware chain with {} middleware(s)", this.middlewares.size());
    }

    public MiddlewareChain add(AgentMiddleware middleware) {
        if (middleware != null) {
            this.middlewares.add(middleware);
        }
        return this;
    }

    public List<AgentMiddleware> getMiddlewares() {
        return Collections.unmodifiableList(middlewares);
    }

    public void executeBeforeModelCall(ChatbotState state) {
        for (AgentMiddleware middleware : middlewares) {
            middleware.beforeModelCall(state);
        }
    }

    public void executeAfterModelCall(ChatbotState state, String response) {
        for (int i = middlewares.size() - 1; i >= 0; i--) {
            middlewares.get(i).afterModelCall(state, response);
        }
    }

    public Function<ChatbotState, ChatbotState> wrap(Function<ChatbotState, ChatbotState> node) {
        Function<ChatbotState, ChatbotState> wrapped = node;
        for (int i = middlewares.size() - 1; i >= 0; i--) {
            AgentMiddleware middleware = middlewares.get(i);
            Function<ChatbotState, ChatbotState> current = wrapped;
            wrapped = state -> middleware.wrapNode(current).apply(state);
        }
        return wrapped;
    }
}
