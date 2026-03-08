package com.yuxi.agentservice.middleware;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.yuxi.agentservice.service.LLMService;
import com.yuxi.agentservice.service.TokenCountService;
import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@Order(20)
@RequiredArgsConstructor
public class SummaryMiddleware implements AgentMiddleware {

    private static final int MIN_MESSAGES_TO_SUMMARIZE = 6;

    private final TokenCountService tokenCountService;
    private final LLMService llmService;

    @Value("${agent.summary.token-threshold:8000}")
    private int defaultTokenThreshold;

    @Value("${agent.summary.retention-ratio:0.3}")
    private double defaultRetentionRatio;

    @Override
    public void beforeModelCall(ChatbotState state) {
        if (state == null || state.getMessages() == null || state.getMessages().size() < MIN_MESSAGES_TO_SUMMARIZE) {
            return;
        }

        String runtimeModel = getStringMetadata(state, RuntimeMetadataKeys.RUNTIME_LLM_MODEL);
        int totalTokens = tokenCountService.countTokens(state.getMessages(), runtimeModel);
        state.getMetadata().put("context_total_tokens", totalTokens);

        int threshold = resolveThreshold(state);
        if (totalTokens <= threshold) {
            return;
        }

        double retentionRatio = resolveRetentionRatio(state);
        List<ChatMessage> messages = new ArrayList<>(state.getMessages());
        int retainCount = Math.max(2, (int) Math.ceil(messages.size() * retentionRatio));
        if (messages.size() <= retainCount + 1) {
            return;
        }

        List<ChatMessage> historyToSummarize = new ArrayList<>(messages.subList(0, messages.size() - retainCount));
        List<ChatMessage> recentMessages = new ArrayList<>(messages.subList(messages.size() - retainCount, messages.size()));

        try {
            String summary = llmService.generate(
                List.of(UserMessage.from(buildSummaryPrompt(historyToSummarize))),
                getStringMetadata(state, RuntimeMetadataKeys.RUNTIME_LLM_PROVIDER),
                runtimeModel);

            List<ChatMessage> compacted = new ArrayList<>();
            compacted.add(SystemMessage.from("历史对话摘要（自动生成）:\n" + summary));
            compacted.addAll(recentMessages);

            List<ChatMessage> existingMessages = state.getMessages();
            existingMessages.clear();
            existingMessages.addAll(compacted);

            int newTokenCount = tokenCountService.countTokens(compacted, runtimeModel);
            state.getMetadata().put("summary_applied", true);
            state.getMetadata().put("summary_before_tokens", totalTokens);
            state.getMetadata().put("summary_after_tokens", newTokenCount);
            state.getMetadata().put("summary_compacted_messages", historyToSummarize.size());
            log.info("SummaryMiddleware compacted context: sessionId={}, tokens {} -> {}, compacted_messages={}",
                state.getSessionId(), totalTokens, newTokenCount, historyToSummarize.size());
        } catch (Exception ex) {
            log.warn("SummaryMiddleware skipped due to summarization failure: {}", ex.getMessage());
        }
    }

    private int resolveThreshold(ChatbotState state) {
        Object value = state.getMetadata().get("summary_token_threshold");
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value != null) {
            try {
                return Integer.parseInt(String.valueOf(value));
            } catch (NumberFormatException ignored) {
            }
        }
        return defaultTokenThreshold;
    }

    private double resolveRetentionRatio(ChatbotState state) {
        Object value = state.getMetadata().get("summary_retention_ratio");
        if (value instanceof Number number) {
            return clampRetention(number.doubleValue());
        }
        if (value != null) {
            try {
                return clampRetention(Double.parseDouble(String.valueOf(value)));
            } catch (NumberFormatException ignored) {
            }
        }
        return clampRetention(defaultRetentionRatio);
    }

    private double clampRetention(double retention) {
        return Math.min(0.8, Math.max(0.1, retention));
    }

    private String getStringMetadata(ChatbotState state, String key) {
        if (state == null || state.getMetadata() == null) {
            return null;
        }
        Object value = state.getMetadata().get(key);
        return value == null ? null : String.valueOf(value);
    }

    private String buildSummaryPrompt(List<ChatMessage> messages) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("请将以下对话历史压缩成简洁摘要，保留事实、用户偏好、未完成任务和关键结论。")
            .append("输出中文，最多8条要点。\n\n对话历史:\n");
        for (ChatMessage message : messages) {
            prompt.append("- ").append(message).append("\n");
        }
        return prompt.toString();
    }
}
