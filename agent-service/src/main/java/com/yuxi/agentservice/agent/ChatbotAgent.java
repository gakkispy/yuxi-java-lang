package com.yuxi.agentservice.agent;

import java.util.List;
import java.util.Map;

import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Component;

import com.yuxi.agentservice.agent.base.BaseGraphAgent;
import com.yuxi.agentservice.annotation.AgentComponent;
import com.yuxi.agentservice.service.chatbot.ChatbotGraphOrchestrator;
import com.yuxi.agentservice.state.ChatbotState;
import com.yuxi.api.agent.dto.AgentInfo;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@Component
@RequiredArgsConstructor
@AgentComponent(
    name = "chatbot",
    description = "Basic conversational agent",
    capabilities = {"chat", "rag", "tools"}
)
public class ChatbotAgent extends BaseGraphAgent implements IAgent {

    private final ChatbotGraphOrchestrator chatbotGraphOrchestrator;

    @Override
    public AgentInfo getInfo() {
        return buildAgentInfo(
            "chatbot",
            "Chatbot Agent",
            "Basic conversational agent",
            List.of("chat", "rag", "tools")
        );
    }

    @Override
    public ChatbotState execute(AgentExecutionRequest request) {
        return chatbotGraphOrchestrator.execute(request);
    }

    @Override
    public Flux<ServerSentEvent<Map<String, Object>>> stream(AgentExecutionRequest request) {
        return chatbotGraphOrchestrator.stream(request);
    }
}
