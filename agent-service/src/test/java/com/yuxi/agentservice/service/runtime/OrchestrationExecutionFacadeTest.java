package com.yuxi.agentservice.service.runtime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.yuxi.agentservice.checkpoint.RedisCheckpointer;
import com.yuxi.agentservice.middleware.RuntimeMetadataKeys;
import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;

class OrchestrationExecutionFacadeTest {

    private OrchestrationExecutionFacade facade;

    @BeforeEach
    void setUp() {
        facade = new OrchestrationExecutionFacade(
            mock(RedisCheckpointer.class),
            mock(ExecutionStateInitializer.class)
        );
    }

    @Test
    void buildDoneEvent_shouldAttachReporterMetadataForReporterState() {
        ChatbotState state = stateWith(
            "reporter",
            List.of("mcp-server-chart"),
            List.of(),
            List.of(
                AiMessage.from("stream summary"),
                ToolExecutionResultMessage.from("t1", "database_query", "rows=10")
            )
        );

        Map<String, Object> done = facade.buildDoneEvent("s1", 123L, null, state);

        assertTrue(done.containsKey("metadata"));
        @SuppressWarnings("unchecked")
        Map<String, Object> metadata = (Map<String, Object>) done.get("metadata");
        assertEquals(1L, metadata.get("report_sql_count"));
        assertEquals(0L, metadata.get("report_chart_count"));
        assertEquals(true, metadata.get("report_chart_degraded"));
        assertTrue(String.valueOf(metadata.get("report_markdown")).contains("数据分析报表"));
    }

    @Test
    void buildDoneEvent_shouldSkipReporterMetadataForNonReporterState() {
        ChatbotState state = stateWith(
            "deep_agent",
            List.of("mcp-server-chart"),
            List.of("render_chart"),
            List.of(AiMessage.from("deep summary"))
        );

        Map<String, Object> done = facade.buildDoneEvent("s2", 66L, null, state);

        assertFalse(done.containsKey("metadata"));
    }

    private ChatbotState stateWith(
            String agentGraph,
            List<String> requestedMcps,
            List<String> enabledMcpToolNames,
            List<? extends ChatMessage> messages) {
        Map<String, Object> initData = new HashMap<>();
        initData.put(ChatbotState.MESSAGES_KEY, new ArrayList<>(messages));
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("agent_graph", agentGraph);
        metadata.put(RuntimeMetadataKeys.ENABLED_MCPS, new ArrayList<>(requestedMcps));
        metadata.put("enabled_mcp_tool_names", new ArrayList<>(enabledMcpToolNames));
        initData.put(ChatbotState.METADATA_KEY, metadata);
        return new ChatbotState(initData);
    }
}
