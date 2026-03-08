package com.yuxi.agentservice.service.reporter;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;

public final class ReporterResultAssembler {

    public static final String KEY_SQL_COUNT = "report_sql_count";
    public static final String KEY_CHART_COUNT = "report_chart_count";
    public static final String KEY_SOURCES = "report_sources";
    public static final String KEY_CHART_DEGRADED = "report_chart_degraded";
    public static final String KEY_MARKDOWN = "report_markdown";

    private static final String METADATA_ENABLED_MCP_TOOL_NAMES = "enabled_mcp_tool_names";

    private ReporterResultAssembler() {
    }

    public static ReporterSummary summarize(ChatbotState state, List<String> requestedMcps) {
        List<String> enabledMcpToolNames = toStringList(state == null ? null : state.getMetadata().get(METADATA_ENABLED_MCP_TOOL_NAMES));
        List<ToolExecutionResultMessage> toolResults = extractToolResults(state == null ? null : state.getMessages());

        long sqlCount = toolResults.stream()
            .filter(result -> isSqlToolName(result.toolName()))
            .count();
        long chartCount = toolResults.stream()
            .filter(result -> isChartToolName(result.toolName()))
            .count();

        Set<String> reportSources = new LinkedHashSet<>();
        for (ToolExecutionResultMessage result : toolResults) {
            if (result.toolName() != null && !result.toolName().isBlank()) {
                reportSources.add(result.toolName());
            }
        }

        List<String> effectiveRequestedMcps = requestedMcps == null ? List.of() : requestedMcps;
        boolean chartRequested = effectiveRequestedMcps.stream().anyMatch(ReporterResultAssembler::isChartProviderName);
        boolean chartAvailable = enabledMcpToolNames.stream().anyMatch(ReporterResultAssembler::isChartToolName);
        boolean chartDegraded = chartRequested && !chartAvailable;

        String lastAssistantText = extractLastAssistantText(state == null ? null : state.getMessages());
        String markdownReport = buildMarkdownReport(lastAssistantText, sqlCount, chartCount, reportSources, chartDegraded);

        return new ReporterSummary(
            sqlCount,
            chartCount,
            new ArrayList<>(reportSources),
            chartDegraded,
            markdownReport
        );
    }

    public static void applyToState(ChatbotState state, ReporterSummary summary, boolean appendFinalMessage) {
        if (state == null || summary == null) {
            return;
        }
        if (state.getMetadata() == null) {
            state.data().put(ChatbotState.METADATA_KEY, new java.util.HashMap<String, Object>());
        }
        state.getMetadata().put(KEY_SQL_COUNT, summary.sqlCount());
        state.getMetadata().put(KEY_CHART_COUNT, summary.chartCount());
        state.getMetadata().put(KEY_SOURCES, new ArrayList<>(summary.sources()));
        state.getMetadata().put(KEY_CHART_DEGRADED, summary.chartDegraded());
        state.getMetadata().put(KEY_MARKDOWN, summary.markdown());

        if (appendFinalMessage) {
            state.getMessages().add(AiMessage.from(summary.markdown()));
        }
    }

    public static Map<String, Object> toMetadataMap(ReporterSummary summary) {
        return Map.of(
            KEY_SQL_COUNT, summary.sqlCount(),
            KEY_CHART_COUNT, summary.chartCount(),
            KEY_SOURCES, new ArrayList<>(summary.sources()),
            KEY_CHART_DEGRADED, summary.chartDegraded(),
            KEY_MARKDOWN, summary.markdown()
        );
    }

    private static List<ToolExecutionResultMessage> extractToolResults(List<ChatMessage> messages) {
        List<ToolExecutionResultMessage> results = new ArrayList<>();
        if (messages == null) {
            return results;
        }
        for (ChatMessage message : messages) {
            if (message instanceof ToolExecutionResultMessage toolResult) {
                results.add(toolResult);
            }
        }
        return results;
    }

    private static String extractLastAssistantText(List<ChatMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return "";
        }
        for (int index = messages.size() - 1; index >= 0; index--) {
            ChatMessage message = messages.get(index);
            if (message instanceof AiMessage aiMessage) {
                return aiMessage.text() == null ? "" : aiMessage.text();
            }
        }
        return "";
    }

    private static String buildMarkdownReport(
            String summary,
            long sqlCount,
            long chartCount,
            Set<String> sources,
            boolean chartDegraded) {
        String normalizedSummary = summary == null || summary.isBlank()
            ? "未获取到可展示的模型摘要，已基于工具结果生成结构化报表。"
            : summary;

        StringBuilder report = new StringBuilder();
        report.append("# 数据分析报表\n\n");
        report.append("## 结论摘要\n");
        report.append(normalizedSummary).append("\n\n");
        report.append("## 执行统计\n");
        report.append("- SQL 查询次数: ").append(sqlCount).append("\n");
        report.append("- 图表调用次数: ").append(chartCount).append("\n");

        if (sources.isEmpty()) {
            report.append("- 数据来源: 无工具输出\n\n");
        } else {
            report.append("- 数据来源: ").append(String.join(", ", sources)).append("\n\n");
        }

        report.append("## 图表状态\n");
        if (chartDegraded) {
            report.append("chart MCP 当前不可用，已自动降级为纯文本报表。\n");
        } else if (chartCount > 0) {
            report.append("图表工具已调用，可基于返回结果渲染可视化内容。\n");
        } else {
            report.append("本次未生成图表，输出为文本分析结果。\n");
        }

        return report.toString();
    }

    private static List<String> toStringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<String> normalized = new ArrayList<>();
        for (Object item : list) {
            if (item != null) {
                normalized.add(String.valueOf(item));
            }
        }
        return normalized;
    }

    private static boolean isSqlToolName(String toolName) {
        if (toolName == null || toolName.isBlank()) {
            return false;
        }
        String normalized = toolName.toLowerCase();
        return normalized.contains("sql")
            || normalized.contains("query")
            || normalized.contains("database");
    }

    private static boolean isChartToolName(String toolName) {
        if (toolName == null || toolName.isBlank()) {
            return false;
        }
        String normalized = toolName.toLowerCase();
        return normalized.contains("chart")
            || normalized.contains("plot")
            || normalized.contains("graph");
    }

    private static boolean isChartProviderName(String provider) {
        if (provider == null || provider.isBlank()) {
            return false;
        }
        String normalized = provider.toLowerCase();
        return normalized.contains("chart") || normalized.contains("plot");
    }

    public record ReporterSummary(
            long sqlCount,
            long chartCount,
            List<String> sources,
            boolean chartDegraded,
            String markdown) {
    }
}