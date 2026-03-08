package com.yuxi.agentservice.agent;

import java.util.List;
import java.util.Map;

import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Component;

import com.yuxi.agentservice.agent.base.BaseGraphAgent;
import com.yuxi.agentservice.annotation.AgentComponent;
import com.yuxi.agentservice.service.reporter.ReporterGraphOrchestrator;
import com.yuxi.agentservice.state.ChatbotState;
import com.yuxi.api.agent.dto.AgentInfo;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@Component
@RequiredArgsConstructor
@AgentComponent(
    name = "reporter",
    description = "SQL reporting and chart generation agent",
    capabilities = {"files", "sql", "report", "charts"}
)
public class ReporterAgent extends BaseGraphAgent implements IAgent {

    private final ReporterGraphOrchestrator reporterGraphOrchestrator;

    @Override
    public AgentInfo getInfo() {
        return buildAgentInfo(
            "reporter",
            "Reporter Agent",
            "SQL reporting and chart generation agent",
            List.of("files", "sql", "report", "charts")
        );
    }

    @Override
    public ChatbotState execute(AgentExecutionRequest request) {
        return reporterGraphOrchestrator.execute(request);
    }

    @Override
    public Flux<ServerSentEvent<Map<String, Object>>> stream(AgentExecutionRequest request) {
        return reporterGraphOrchestrator.stream(request);
    }
}
