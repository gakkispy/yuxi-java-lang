package com.yuxi.agentservice.agent;

import java.util.Map;

import org.springframework.http.codec.ServerSentEvent;

import com.yuxi.agentservice.state.ChatbotState;
import com.yuxi.api.agent.dto.AgentInfo;

import reactor.core.publisher.Flux;

public interface IAgent {

    AgentInfo getInfo();

    ChatbotState execute(AgentExecutionRequest request);

    Flux<ServerSentEvent<Map<String, Object>>> stream(AgentExecutionRequest request);
}
