package com.yuxi.agentservice.service.reporter;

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

import com.yuxi.agentservice.agent.AgentExecutionRequest;
import com.yuxi.agentservice.config.ReporterContextProperties;
import com.yuxi.agentservice.service.AgentOrchestratorService;
import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import reactor.core.publisher.Flux;

@ExtendWith(MockitoExtension.class)
class ReporterGraphOrchestratorTest {

    @Mock
    private AgentOrchestratorService runtimeEngine;

    private ReporterContextProperties reporterContextProperties;
    private ReporterGraphOrchestrator orchestrator;

    @BeforeEach
    void setUp() {
        reporterContextProperties = new ReporterContextProperties();
        orchestrator = new ReporterGraphOrchestrator(runtimeEngine, reporterContextProperties);
    }

    @Test
    void execute_shouldMergeDefaultAndRequestMcps() {
        AgentExecutionRequest request = AgentExecutionRequest.builder()
            .sessionId("r1")
            .userId(1L)
            .message("report")
            .knowledgeBaseIds(List.of("kb1"))
            .enabledMcps(List.of("mcp-custom", "mcp-server-chart"))
            .build();

        Map<String, Object> initData = new HashMap<>();
        initData.put(ChatbotState.MESSAGES_KEY, new ArrayList<>());
        initData.put(ChatbotState.METADATA_KEY, new HashMap<>());
        when(runtimeEngine.executeChat(any(), any(), any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(new ChatbotState(initData));

        orchestrator.execute(request);

        verify(runtimeEngine).executeChat(
            eq("r1"),
            eq(1L),
            eq("report"),
            eq(List.of("kb1")),
            eq(null),
            eq(null),
            eq(reporterContextProperties.getSystemPrompt()),
            eq(List.of("mysqlQuery", "mysqlListTables", "mysqlDescribeTable")),
            eq(List.of("mcp-server-chart", "mcp-custom"))
        );
    }

    @Test
    void stream_shouldPropagateReporterPolicies() {
        AgentExecutionRequest request = AgentExecutionRequest.builder()
            .sessionId("r2")
            .userId(2L)
            .message("stream-report")
            .knowledgeBaseIds(List.of("kb2"))
            .enabledMcps(List.of("mcp-custom"))
            .build();

        when(runtimeEngine.executeStreamingChat(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(Flux.empty());

        orchestrator.stream(request).blockLast();

        verify(runtimeEngine).executeStreamingChat(
            eq("r2"),
            eq(2L),
            eq("stream-report"),
            eq(List.of("kb2")),
            eq(null),
            eq(null),
            eq(reporterContextProperties.getSystemPrompt()),
            eq(List.of("mysqlQuery", "mysqlListTables", "mysqlDescribeTable")),
            eq(List.of("mcp-server-chart", "mcp-custom")),
            eq("reporter"),
            argThat(metadata -> metadata != null
                && Boolean.TRUE.equals(metadata.get("reporter_graph_enabled"))
                && reporterContextProperties.getReportLanguagePolicy().equals(metadata.get("reporter_language_policy"))),
            eq(null)
        );
    }

    @Test
    void execute_shouldFinalizeMarkdownAndDegradeWhenChartUnavailable() {
        AgentExecutionRequest request = AgentExecutionRequest.builder()
            .sessionId("r3")
            .userId(3L)
            .message("生成报表")
            .knowledgeBaseIds(List.of("kb3"))
            .build();

        Map<String, Object> initData = new HashMap<>();
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(AiMessage.from("原始结论摘要"));
        messages.add(ToolExecutionResultMessage.from("t1", "database_query", "rows=100"));
        messages.add(ToolExecutionResultMessage.from("t2", "sql_stats", "rows=20"));
        initData.put(ChatbotState.MESSAGES_KEY, messages);
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("enabled_mcp_tool_names", List.of());
        initData.put(ChatbotState.METADATA_KEY, metadata);

        when(runtimeEngine.executeChat(any(), any(), any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(new ChatbotState(initData));

        ChatbotState state = orchestrator.execute(request);

        assertEquals(2L, state.getMetadata().get("report_sql_count"));
        assertEquals(0L, state.getMetadata().get("report_chart_count"));
        assertEquals(true, state.getMetadata().get("report_chart_degraded"));
        assertTrue(state.getMetadata().containsKey("report_markdown"));
        String finalText = state.getMessages().stream()
            .filter(message -> message instanceof AiMessage)
            .map(message -> ((AiMessage) message).text())
            .reduce((first, second) -> second)
            .orElse("");
        assertTrue(finalText.startsWith("# 数据分析报表"));
        assertTrue(finalText.contains("chart MCP 当前不可用"));
    }

    @Test
    void execute_shouldCountChartCallsWhenToolPresent() {
        AgentExecutionRequest request = AgentExecutionRequest.builder()
            .sessionId("r4")
            .userId(4L)
            .message("生成图表报表")
            .knowledgeBaseIds(List.of("kb4"))
            .build();

        Map<String, Object> initData = new HashMap<>();
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(AiMessage.from("图表结论"));
        messages.add(ToolExecutionResultMessage.from("t1", "database_query", "rows=50"));
        messages.add(ToolExecutionResultMessage.from("t2", "render_chart", "ok"));
        initData.put(ChatbotState.MESSAGES_KEY, messages);
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("enabled_mcp_tool_names", List.of("render_chart"));
        initData.put(ChatbotState.METADATA_KEY, metadata);

        when(runtimeEngine.executeChat(any(), any(), any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(new ChatbotState(initData));

        ChatbotState state = orchestrator.execute(request);

        assertEquals(1L, state.getMetadata().get("report_sql_count"));
        assertEquals(1L, state.getMetadata().get("report_chart_count"));
        assertEquals(false, state.getMetadata().get("report_chart_degraded"));
        String markdown = String.valueOf(state.getMetadata().get("report_markdown"));
        assertTrue(markdown.contains("图表工具已调用"));
    }
}
