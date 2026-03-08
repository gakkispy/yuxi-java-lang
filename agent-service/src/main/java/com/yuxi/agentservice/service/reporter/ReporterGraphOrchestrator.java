package com.yuxi.agentservice.service.reporter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.yuxi.agentservice.agent.AgentExecutionRequest;
import com.yuxi.agentservice.config.ReporterContextProperties;
import com.yuxi.agentservice.service.AgentOrchestratorService;
import com.yuxi.agentservice.service.graph.BaseAgentGraphOrchestrator;
import com.yuxi.agentservice.state.ChatbotState;

@Service
public class ReporterGraphOrchestrator extends BaseAgentGraphOrchestrator {

    private static final List<String> DEFAULT_SQL_TOOLS = List.of("mysqlQuery", "mysqlListTables", "mysqlDescribeTable");

    private final ReporterContextProperties reporterContextProperties;

    public ReporterGraphOrchestrator(
            AgentOrchestratorService runtimeEngine,
            ReporterContextProperties reporterContextProperties) {
        super(runtimeEngine);
        this.reporterContextProperties = reporterContextProperties;
    }

    @Override
    protected String agentId() {
        return "reporter";
    }

    @Override
    public ChatbotState execute(AgentExecutionRequest request) {
        ChatbotState state = super.execute(request);
        finalizeReport(state, request);
        return state;
    }

    @Override
    protected String resolveSystemPrompt(AgentExecutionRequest request) {
        return firstNonBlank(request.getSystemPrompt(), reporterContextProperties.getSystemPrompt());
    }

    @Override
    protected List<String> resolveEnabledMcps(AgentExecutionRequest request) {
        return mergeUnique(request.getEnabledMcps(), reporterContextProperties.getDefaultMcps());
    }

    @Override
    protected List<String> resolveEnabledTools(AgentExecutionRequest request) {
        if (!reporterContextProperties.isAllowSqlTools()) {
            return request.getEnabledTools();
        }
        return mergeUnique(request.getEnabledTools(), DEFAULT_SQL_TOOLS);
    }

    @Override
    protected void enrichMetadata(ChatbotState state, AgentExecutionRequest request) {
        state.getMetadata().put("reporter_graph_enabled", true);
        state.getMetadata().put("reporter_allow_sql_tools", reporterContextProperties.isAllowSqlTools());
        state.getMetadata().put("reporter_language_policy", reporterContextProperties.getReportLanguagePolicy());
        state.getMetadata().put("reporter_default_mcps", new ArrayList<>(reporterContextProperties.getDefaultMcps()));
    }

    @Override
    protected Map<String, Object> buildStreamingMetadata(AgentExecutionRequest request) {
        return Map.of(
            "reporter_graph_enabled", true,
            "reporter_allow_sql_tools", reporterContextProperties.isAllowSqlTools(),
            "reporter_language_policy", reporterContextProperties.getReportLanguagePolicy(),
            "reporter_default_mcps", new ArrayList<>(reporterContextProperties.getDefaultMcps())
        );
    }

    private void finalizeReport(ChatbotState state, AgentExecutionRequest request) {
        ReporterResultAssembler.ReporterSummary summary = ReporterResultAssembler.summarize(
            state,
            resolveEnabledMcps(request)
        );
        ReporterResultAssembler.applyToState(state, summary, true);
    }
}
