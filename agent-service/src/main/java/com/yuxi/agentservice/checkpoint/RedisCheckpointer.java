package com.yuxi.agentservice.checkpoint;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import lombok.extern.slf4j.Slf4j;

/**
 * RedisCheckpointer - State persistence for LangGraph4j using Redis
 * 
 * Implements checkpoint functionality to save and restore agent state
 * Based on agent-service-rebuild-plan.md Week 7 deliverable
 */
@Slf4j
@Component
public class RedisCheckpointer {
    
    private static final String CHECKPOINT_KEY_PREFIX = "agent:checkpoint:";
    private static final String FILESYSTEM_KEY_PREFIX = "agent:checkpoint:fs:";
    private static final String INTERRUPT_KEY_PREFIX = "agent:checkpoint:interrupt:";
    private static final long DEFAULT_TTL_DAYS = 7;
    
    private final RedisTemplate<String, Object> redisTemplate;
    
    public RedisCheckpointer(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }
    
    /**
     * Save checkpoint
     * 
     * @param sessionId Session identifier
     * @param state State object to save
     * @param ttlDays Time to live in days
     */
    public void saveCheckpoint(String sessionId, Object state, long ttlDays) {
        try {
            String key = buildKey(sessionId);
            Object payload = toPersistedPayload(state);
            redisTemplate.opsForValue().set(key, payload, Duration.ofDays(ttlDays));
            persistFilesystemState(sessionId, state, ttlDays);
            log.debug("Saved checkpoint for session: {}", sessionId);
        } catch (Exception e) {
            log.error("Failed to save checkpoint for session: {}", sessionId, e);
            throw new RuntimeException("Failed to save checkpoint", e);
        }
    }
    
    /**
     * Save checkpoint with default TTL
     */
    public void saveCheckpoint(String sessionId, Object state) {
        saveCheckpoint(sessionId, state, DEFAULT_TTL_DAYS);
    }
    
    /**
     * Load checkpoint
     * 
     * @param sessionId Session identifier
     * @param stateClass Class of the state object
     * @return Optional containing the state if found
     */
    public <T> Optional<T> loadCheckpoint(String sessionId, Class<T> stateClass) {
        try {
            String key = buildKey(sessionId);
            Object value = redisTemplate.opsForValue().get(key);
            
            if (value == null) {
                log.debug("No checkpoint found for session: {}", sessionId);
                return Optional.empty();
            }
            
            // Type check and cast
            if (stateClass.isInstance(value)) {
                restoreFilesystemState(sessionId, value);
                log.debug("Loaded checkpoint for session: {}", sessionId);
                return Optional.of(stateClass.cast(value));
            } else if (stateClass.equals(ChatbotState.class) && value instanceof Map<?, ?> mapValue) {
                ChatbotState reconstructed = fromPersistedChatbotState(mapValue);
                restoreFilesystemState(sessionId, reconstructed);
                log.debug("Loaded checkpoint map payload for session: {}", sessionId);
                return Optional.of(stateClass.cast(reconstructed));
            } else {
                log.warn("Checkpoint type mismatch for session: {}. Expected: {}, Found: {}", 
                    sessionId, stateClass.getName(), value.getClass().getName());
                return Optional.empty();
            }
        } catch (Exception e) {
            log.error("Failed to load checkpoint for session: {}", sessionId, e);
            return Optional.empty();
        }
    }
    
    /**
     * Delete checkpoint
     */
    public boolean deleteCheckpoint(String sessionId) {
        try {
            String key = buildKey(sessionId);
            String fsKey = buildFilesystemKey(sessionId);
            String interruptKey = buildInterruptKey(sessionId);
            Boolean deleted = redisTemplate.delete(key);
            redisTemplate.delete(fsKey);
            redisTemplate.delete(interruptKey);
            log.debug("Deleted checkpoint for session: {}, success: {}", sessionId, deleted);
            return Boolean.TRUE.equals(deleted);
        } catch (Exception e) {
            log.error("Failed to delete checkpoint for session: {}", sessionId, e);
            return false;
        }
    }
    
    /**
     * Check if checkpoint exists
     */
    public boolean hasCheckpoint(String sessionId) {
        try {
            String key = buildKey(sessionId);
            Boolean exists = redisTemplate.hasKey(key);
            return Boolean.TRUE.equals(exists);
        } catch (Exception e) {
            log.error("Failed to check checkpoint existence for session: {}", sessionId, e);
            return false;
        }
    }
    
    /**
     * Extend TTL for checkpoint
     */
    public boolean extendTTL(String sessionId, long ttlDays) {
        try {
            String key = buildKey(sessionId);
            String fsKey = buildFilesystemKey(sessionId);
            String interruptKey = buildInterruptKey(sessionId);
            Boolean success = redisTemplate.expire(key, ttlDays, TimeUnit.DAYS);
            redisTemplate.expire(fsKey, ttlDays, TimeUnit.DAYS);
            redisTemplate.expire(interruptKey, ttlDays, TimeUnit.DAYS);
            log.debug("Extended TTL for session: {}, success: {}", sessionId, success);
            return Boolean.TRUE.equals(success);
        } catch (Exception e) {
            log.error("Failed to extend TTL for session: {}", sessionId, e);
            return false;
        }
    }

    public void onStateSave(String sessionId, ChatbotState state) {
        saveCheckpoint(sessionId, state, DEFAULT_TTL_DAYS);
    }

    public Optional<ChatbotState> onStateLoad(String sessionId) {
        return loadCheckpoint(sessionId, ChatbotState.class);
    }

    public void savePendingInterrupt(String sessionId, String pendingAction, String reason, long timestamp, long ttlDays) {
        String key = buildInterruptKey(sessionId);
        Map<String, Object> payload = new HashMap<>();
        payload.put("pendingAction", pendingAction);
        payload.put("reason", reason);
        payload.put("timestamp", timestamp);
        redisTemplate.delete(key);
        redisTemplate.opsForHash().putAll(key, payload);
        redisTemplate.expire(key, ttlDays, TimeUnit.DAYS);
    }

    public Optional<Map<String, Object>> loadPendingInterrupt(String sessionId) {
        String key = buildInterruptKey(sessionId);
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(key);
        if (entries == null || entries.isEmpty()) {
            return Optional.empty();
        }

        Map<String, Object> mapped = new HashMap<>();
        for (Map.Entry<Object, Object> entry : entries.entrySet()) {
            if (entry.getKey() != null) {
                mapped.put(String.valueOf(entry.getKey()), entry.getValue());
            }
        }
        return Optional.of(mapped);
    }

    public void clearPendingInterrupt(String sessionId) {
        redisTemplate.delete(buildInterruptKey(sessionId));
    }

    private void persistFilesystemState(String sessionId, Object state, long ttlDays) {
        if (!(state instanceof ChatbotState chatbotState)) {
            return;
        }

        Map<String, String> filesystemState = chatbotState.getFilesystemState();
        String fsKey = buildFilesystemKey(sessionId);

        redisTemplate.delete(fsKey);
        if (filesystemState == null || filesystemState.isEmpty()) {
            return;
        }

        redisTemplate.opsForHash().putAll(fsKey, new HashMap<>(filesystemState));
        redisTemplate.expire(fsKey, ttlDays, TimeUnit.DAYS);
    }

    private void restoreFilesystemState(String sessionId, Object state) {
        if (!(state instanceof ChatbotState chatbotState)) {
            return;
        }

        String fsKey = buildFilesystemKey(sessionId);
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(fsKey);
        if (entries == null || entries.isEmpty()) {
            return;
        }

        Map<String, String> filesystemState = new HashMap<>();
        for (Map.Entry<Object, Object> entry : entries.entrySet()) {
            if (entry.getKey() != null) {
                String path = String.valueOf(entry.getKey());
                String content = entry.getValue() == null ? "" : String.valueOf(entry.getValue());
                filesystemState.put(path, content);
            }
        }
        chatbotState.setFilesystemState(filesystemState);
    }

    private Object toPersistedPayload(Object state) {
        if (!(state instanceof ChatbotState chatbotState)) {
            return state;
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put(ChatbotState.SESSION_ID_KEY, chatbotState.getSessionId());
        payload.put(ChatbotState.USER_ID_KEY, chatbotState.getUserId());
        payload.put(ChatbotState.KB_IDS_KEY, new ArrayList<>(chatbotState.getKnowledgeBaseIds()));
        payload.put(ChatbotState.NEXT_ACTION_KEY, chatbotState.getNextAction());
        payload.put(ChatbotState.METADATA_KEY, new HashMap<>(chatbotState.getMetadata()));
        payload.put(ChatbotState.TODO_LIST_KEY, new HashMap<>(chatbotState.getTodoList()));
        payload.put(ChatbotState.FILESYSTEM_STATE_KEY, new HashMap<>(chatbotState.getFilesystemState()));
        payload.put(ChatbotState.ATTACHMENTS_KEY, new ArrayList<>(chatbotState.getAttachments()));
        payload.put(ChatbotState.ERROR_KEY, chatbotState.getError());
        payload.put(ChatbotState.COMPLETED_KEY, chatbotState.getCompleted());
        payload.put(ChatbotState.MESSAGES_KEY, serializeMessages(chatbotState.getMessages()));
        return payload;
    }

    @SuppressWarnings("unchecked")
    private ChatbotState fromPersistedChatbotState(Map<?, ?> raw) {
        Map<String, Object> initData = new HashMap<>();

        initData.put(ChatbotState.SESSION_ID_KEY, raw.get(ChatbotState.SESSION_ID_KEY));
        initData.put(ChatbotState.USER_ID_KEY, raw.get(ChatbotState.USER_ID_KEY));
        initData.put(ChatbotState.KB_IDS_KEY, toStringList(raw.get(ChatbotState.KB_IDS_KEY)));
        Object nextAction = raw.get(ChatbotState.NEXT_ACTION_KEY);
        initData.put(ChatbotState.NEXT_ACTION_KEY, nextAction == null ? "end" : nextAction);
        initData.put(ChatbotState.METADATA_KEY, toObjectMap(raw.get(ChatbotState.METADATA_KEY)));
        initData.put(ChatbotState.TODO_LIST_KEY, toObjectMap(raw.get(ChatbotState.TODO_LIST_KEY)));
        initData.put(ChatbotState.FILESYSTEM_STATE_KEY, toStringMap(raw.get(ChatbotState.FILESYSTEM_STATE_KEY)));
        Object attachments = raw.get(ChatbotState.ATTACHMENTS_KEY);
        initData.put(ChatbotState.ATTACHMENTS_KEY, attachments == null ? new ArrayList<>() : attachments);
        initData.put(ChatbotState.ERROR_KEY, raw.get(ChatbotState.ERROR_KEY));
        Object completed = raw.get(ChatbotState.COMPLETED_KEY);
        initData.put(ChatbotState.COMPLETED_KEY, completed == null ? false : completed);
        initData.put(ChatbotState.MESSAGES_KEY, deserializeMessages(raw.get(ChatbotState.MESSAGES_KEY)));
        return new ChatbotState(initData);
    }

    private List<Map<String, String>> serializeMessages(List<ChatMessage> messages) {
        List<Map<String, String>> serialized = new ArrayList<>();
        if (messages == null) {
            return serialized;
        }
        for (ChatMessage message : messages) {
            Map<String, String> entry = new HashMap<>();
            if (message instanceof UserMessage userMessage) {
                entry.put("role", "user");
                entry.put("text", userMessage.singleText());
            } else if (message instanceof SystemMessage systemMessage) {
                entry.put("role", "system");
                entry.put("text", systemMessage.text());
            } else if (message instanceof AiMessage aiMessage) {
                entry.put("role", "ai");
                entry.put("text", aiMessage.text());
            } else if (message instanceof ToolExecutionResultMessage toolMessage) {
                entry.put("role", "tool");
                entry.put("text", toolMessage.text());
            } else if (message != null) {
                entry.put("role", "unknown");
                entry.put("text", message.toString());
            }
            if (!entry.isEmpty()) {
                serialized.add(entry);
            }
        }
        return serialized;
    }

    private List<ChatMessage> deserializeMessages(Object rawMessages) {
        List<ChatMessage> messages = new ArrayList<>();
        if (!(rawMessages instanceof List<?> list)) {
            return messages;
        }
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                continue;
            }
            String role = map.get("role") == null ? "" : String.valueOf(map.get("role"));
            String text = map.get("text") == null ? "" : String.valueOf(map.get("text"));
            switch (role) {
                case "user" -> messages.add(UserMessage.from(text));
                case "system" -> messages.add(SystemMessage.from(text));
                case "ai" -> messages.add(AiMessage.from(text));
                default -> {
                }
            }
        }
        return messages;
    }

    private List<String> toStringList(Object value) {
        List<String> result = new ArrayList<>();
        if (!(value instanceof List<?> list)) {
            return result;
        }
        for (Object item : list) {
            if (item != null) {
                result.add(String.valueOf(item));
            }
        }
        return result;
    }

    private Map<String, Object> toObjectMap(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return new HashMap<>();
        }
        Map<String, Object> result = new HashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() != null) {
                result.put(String.valueOf(entry.getKey()), entry.getValue());
            }
        }
        return result;
    }

    private Map<String, String> toStringMap(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            return new HashMap<>();
        }
        Map<String, String> result = new HashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() != null) {
                result.put(String.valueOf(entry.getKey()), entry.getValue() == null ? "" : String.valueOf(entry.getValue()));
            }
        }
        return result;
    }
    
    private String buildKey(String sessionId) {
        return CHECKPOINT_KEY_PREFIX + sessionId;
    }

    private String buildFilesystemKey(String sessionId) {
        return FILESYSTEM_KEY_PREFIX + sessionId;
    }

    private String buildInterruptKey(String sessionId) {
        return INTERRUPT_KEY_PREFIX + sessionId;
    }
}
