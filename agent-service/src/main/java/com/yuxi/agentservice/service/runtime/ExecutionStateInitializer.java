package com.yuxi.agentservice.service.runtime;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.yuxi.agentservice.checkpoint.RedisCheckpointer;
import com.yuxi.agentservice.middleware.RuntimeMetadataKeys;
import com.yuxi.agentservice.state.Attachment;
import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.data.message.UserMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class ExecutionStateInitializer {

    private static final String METADATA_ATTACHMENTS_PROMPT_INJECTED = "attachments_prompt_injected";
    private static final String METADATA_ATTACHMENTS_FILESYSTEM_SYNCED = "attachments_filesystem_synced";

    private final RedisCheckpointer checkpointer;

    public ChatbotState loadOrCreate(String sessionId, Long userId, List<String> knowledgeBaseIds) {
        return checkpointer.loadCheckpoint(sessionId, ChatbotState.class)
            .orElseGet(() -> createInitialState(sessionId, userId, knowledgeBaseIds));
    }

    public void applyRuntimeMetadata(
            ChatbotState state,
            String provider,
            String model,
            String systemPrompt,
            List<String> enabledTools,
            List<String> enabledMcps) {
        if (provider != null && !provider.isBlank()) {
            state.getMetadata().put(RuntimeMetadataKeys.LLM_PROVIDER, provider);
        }
        if (model != null && !model.isBlank()) {
            state.getMetadata().put(RuntimeMetadataKeys.LLM_MODEL, model);
        }
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            state.getMetadata().put(RuntimeMetadataKeys.SYSTEM_PROMPT, systemPrompt);
        }
        if (enabledTools != null) {
            state.getMetadata().put(RuntimeMetadataKeys.ENABLED_TOOLS, new ArrayList<>(enabledTools));
        }
        if (enabledMcps != null) {
            state.getMetadata().put(RuntimeMetadataKeys.ENABLED_MCPS, new ArrayList<>(enabledMcps));
        }
    }

    public void prepareStreamingAttachments(ChatbotState state, List<Attachment> attachments) {
        if (attachments != null && !attachments.isEmpty()) {
            state.setAttachments(attachments);
            state.getMetadata().remove(METADATA_ATTACHMENTS_PROMPT_INJECTED);
            state.getMetadata().remove(METADATA_ATTACHMENTS_FILESYSTEM_SYNCED);
        }
    }

    public void appendUserMessage(ChatbotState state, String message) {
        state.getMessages().add(UserMessage.from(message));
    }

    public ChatbotState createInitialState(String sessionId, Long userId, List<String> knowledgeBaseIds) {
        Map<String, Object> initData = new HashMap<>();
        initData.put(ChatbotState.SESSION_ID_KEY, sessionId);
        initData.put(ChatbotState.USER_ID_KEY, userId);
        initData.put("agentType", "chatbot");
        initData.put(ChatbotState.KB_IDS_KEY, knowledgeBaseIds != null ? knowledgeBaseIds : new ArrayList<>());
        initData.put(ChatbotState.MESSAGES_KEY, new ArrayList<>());
        initData.put(ChatbotState.METADATA_KEY, new HashMap<>());
        initData.put(ChatbotState.TODO_LIST_KEY, new HashMap<>());
        initData.put(ChatbotState.FILESYSTEM_STATE_KEY, new HashMap<>());
        initData.put(ChatbotState.ATTACHMENTS_KEY, new ArrayList<>());
        initData.put(ChatbotState.COMPLETED_KEY, false);
        return new ChatbotState(initData);
    }

    public void applyCompletionStats(ChatbotState state, long elapsedMillis) {
        try {
            state.setCompleted(true);
        } catch (UnsupportedOperationException ignore) {
            log.debug("State map is immutable when setting completed for session {}", state.getSessionId());
        }
        try {
            state.getMetadata().put("total_time_ms", elapsedMillis);
        } catch (UnsupportedOperationException ignore) {
            log.debug("Metadata map is immutable when setting total_time_ms for session {}", state.getSessionId());
        }
    }
}
