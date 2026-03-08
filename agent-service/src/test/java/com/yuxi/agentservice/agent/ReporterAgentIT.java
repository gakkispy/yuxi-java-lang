package com.yuxi.agentservice.agent;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.yuxi.agentservice.config.ReporterContextProperties;
import com.yuxi.agentservice.service.AgentOrchestratorService;
import com.yuxi.agentservice.service.reporter.ReporterGraphOrchestrator;
import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;

@ExtendWith(MockitoExtension.class)
class ReporterAgentIT {

    @Mock
    private AgentOrchestratorService runtimeEngine;

    private ReporterAgent reporterAgent;

    @BeforeEach
    void setUp() {
        ReporterContextProperties reporterContextProperties = new ReporterContextProperties();
        ReporterGraphOrchestrator reporterGraphOrchestrator = new ReporterGraphOrchestrator(runtimeEngine, reporterContextProperties);
        reporterAgent = new ReporterAgent(reporterGraphOrchestrator);
    }

    @Test
    void shouldGenerateMarkdownReportAndMetadata() {
        AgentExecutionRequest request = AgentExecutionRequest.builder()
            .sessionId("reporter-it-1")
            .userId(21L)
            .message("输出本周销售报表")
            .knowledgeBaseIds(List.of("kb-report"))
            .enabledMcps(List.of("mcp-server-chart"))
            .build();

        Map<String, Object> initData = new HashMap<>();
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(AiMessage.from("销售趋势向上"));
        messages.add(ToolExecutionResultMessage.from("t1", "mysqlQuery", "ok"));
        initData.put(ChatbotState.MESSAGES_KEY, messages);
        initData.put(ChatbotState.METADATA_KEY, new HashMap<>(Map.of("enabled_mcp_tool_names", List.of())));

        when(runtimeEngine.executeChat(any(), any(), any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(new ChatbotState(initData));

        ChatbotState result = reporterAgent.execute(request);

        assertEquals("reporter", result.getMetadata().get("agent_graph"));
        assertTrue(result.getMetadata().containsKey("report_markdown"));
        String markdown = String.valueOf(result.getMetadata().get("report_markdown"));
        assertTrue(markdown.startsWith("# 数据分析报表"));
        assertTrue(result.getMessages().stream().anyMatch(m -> m instanceof AiMessage ai && ai.text() != null && ai.text().startsWith("# 数据分析报表")));
    }
}
