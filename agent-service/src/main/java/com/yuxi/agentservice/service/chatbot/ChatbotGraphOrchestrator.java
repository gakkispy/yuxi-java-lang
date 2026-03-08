package com.yuxi.agentservice.service.chatbot;

import org.springframework.stereotype.Service;

import com.yuxi.agentservice.agent.AgentExecutionRequest;
import com.yuxi.agentservice.config.ChatbotContextProperties;
import com.yuxi.agentservice.service.AgentOrchestratorService;
import com.yuxi.agentservice.service.graph.BaseAgentGraphOrchestrator;

@Service
public class ChatbotGraphOrchestrator extends BaseAgentGraphOrchestrator {

    private final ChatbotContextProperties chatbotContextProperties;

    public ChatbotGraphOrchestrator(
            AgentOrchestratorService runtimeEngine,
            ChatbotContextProperties chatbotContextProperties) {
        super(runtimeEngine);
        this.chatbotContextProperties = chatbotContextProperties;
    }

    @Override
    protected String agentId() {
        return "chatbot";
    }

    @Override
    protected String resolveSystemPrompt(AgentExecutionRequest request) {
        return firstNonBlank(request.getSystemPrompt(), chatbotContextProperties.getSystemPrompt());
    }
}
