package com.yuxi.agentservice.service.runtime.graph;

import static org.bsc.langgraph4j.GraphDefinition.*;
import static org.bsc.langgraph4j.action.AsyncNodeAction.*;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

import org.bsc.langgraph4j.CompiledGraph;
import org.bsc.langgraph4j.StateGraph;
import org.springframework.stereotype.Component;

import com.yuxi.agentservice.state.ChatbotState;

@Component
public class GraphAssemblyFactory {

    public CompiledGraph<ChatbotState> compileChatbotGraph(
            Function<ChatbotState, Map<String, Object>> prepareAction,
            Function<ChatbotState, Map<String, Object>> agentAction,
            Function<ChatbotState, Map<String, Object>> toolAction,
            Function<ChatbotState, String> routeAfterAgent) throws Exception {

        var workflow = new StateGraph<>(ChatbotState.SCHEMA, initData -> new ChatbotState(initData));

        workflow.addNode("prepare", node_async(prepareAction::apply));
        workflow.addNode("agent", node_async(agentAction::apply));
        workflow.addNode("tools", node_async(toolAction::apply));

        workflow.addEdge(START, "prepare");
        workflow.addEdge("prepare", "agent");

        workflow.addConditionalEdges(
            "agent",
            state -> CompletableFuture.completedFuture(routeAfterAgent.apply(state)),
            Map.of(
                "continue", "tools",
                "end", END
            )
        );

        workflow.addEdge("tools", "agent");

        return workflow.compile();
    }
}
