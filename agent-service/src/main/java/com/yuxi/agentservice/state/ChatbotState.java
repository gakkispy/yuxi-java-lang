/*
 * @Date: 2026-02-12 10:31:35
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-25 17:04:26
 * @FilePath: /Yuxi-Know/java/agent-service/src/main/java/com/yuxi/agentservice/state/ChatbotState.java
 */
package com.yuxi.agentservice.state;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.bsc.langgraph4j.state.AgentState;
import org.bsc.langgraph4j.state.Channel;
import org.bsc.langgraph4j.state.Channels;

import dev.langchain4j.data.message.ChatMessage;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * ChatbotState - State definition for LangGraph4j StateGraph
 * Represents the state of a conversation session extending AgentState
 * 
 * Phase 2 Step 7.2: Refactored to extend AgentState for StateGraph integration
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class ChatbotState extends AgentState {
    
    // State keys
    public static final String MESSAGES_KEY = "messages";
    public static final String SESSION_ID_KEY = "sessionId";
    public static final String USER_ID_KEY = "userId";
    public static final String KB_IDS_KEY = "knowledgeBaseIds";
    public static final String NEXT_ACTION_KEY = "nextAction";
    public static final String METADATA_KEY = "metadata";
    public static final String TODO_LIST_KEY = "todoList";
    public static final String FILESYSTEM_STATE_KEY = "filesystemState";
    public static final String ATTACHMENTS_KEY = "attachments";
    public static final String ERROR_KEY = "error";
    public static final String COMPLETED_KEY = "completed";
    
    // Define state schema
    public static final Map<String, Channel<?>> SCHEMA = Map.ofEntries(
        Map.entry(MESSAGES_KEY, Channels.appender(ArrayList::new)),
        Map.entry(KB_IDS_KEY, Channels.<List<String>>base(ArrayList::new)),
        Map.entry(NEXT_ACTION_KEY, Channels.<String>base(() -> "end")),
        Map.entry(METADATA_KEY, Channels.<Map<String, Object>>base((Supplier<Map<String, Object>>) HashMap::new)),
        Map.entry(TODO_LIST_KEY, Channels.<Map<String, Object>>base((Supplier<Map<String, Object>>) HashMap::new)),
        Map.entry(FILESYSTEM_STATE_KEY, Channels.<Map<String, String>>base((Supplier<Map<String, String>>) HashMap::new)),
        Map.entry(ATTACHMENTS_KEY, Channels.<List<Attachment>>base(ArrayList::new)),
        Map.entry(ERROR_KEY, Channels.<String>base(() -> "")),
        Map.entry(COMPLETED_KEY, Channels.<Boolean>base(() -> false))
    );
    
    public ChatbotState(Map<String, Object> initData) {
        super(initData == null ? new HashMap<>() : new HashMap<>(initData));
    }
    
    public List<ChatMessage> getMessages() {
        return this.<List<ChatMessage>>value(MESSAGES_KEY).orElse(new ArrayList<>());
    }
    
    public Map<String, Object> getMetadata() {
        return this.<Map<String, Object>>value(METADATA_KEY).orElse(new HashMap<>());
    }

    public Map<String, Object> getTodoList() {
        return this.<Map<String, Object>>value(TODO_LIST_KEY).orElse(new HashMap<>());
    }

    public void putTodoItem(String key, Object value) {
        Map<String, Object> todos = new HashMap<>(getTodoList());
        todos.put(key, value);
        this.data().put(TODO_LIST_KEY, todos);
    }

    public Map<String, String> getFilesystemState() {
        Map<String, String> filesystem = this.<Map<String, String>>value(FILESYSTEM_STATE_KEY).orElse(null);
        if (filesystem != null && !filesystem.isEmpty()) {
            return filesystem;
        }
        Object fromMetadata = getMetadata().get(FILESYSTEM_STATE_KEY);
        if (fromMetadata instanceof Map<?, ?> rawMap) {
            Map<String, String> casted = new HashMap<>();
            for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                if (entry.getKey() != null) {
                    casted.put(String.valueOf(entry.getKey()), entry.getValue() == null ? "" : String.valueOf(entry.getValue()));
                }
            }
            if (!casted.isEmpty()) {
                return casted;
            }
        }
        return filesystem != null ? filesystem : new HashMap<>();
    }

    public void setFilesystemState(Map<String, String> filesystemState) {
        Map<String, String> copied = filesystemState == null ? new HashMap<>() : new HashMap<>(filesystemState);
        try {
            this.data().put(FILESYSTEM_STATE_KEY, copied);
        } catch (UnsupportedOperationException ex) {
            getMetadata().put(FILESYSTEM_STATE_KEY, copied);
        }
    }

    public void addFile(String path, String content) {
        if (path == null || path.isBlank()) {
            return;
        }
        Map<String, String> filesystem = new HashMap<>(getFilesystemState());
        filesystem.put(path, content == null ? "" : content);
        try {
            this.data().put(FILESYSTEM_STATE_KEY, filesystem);
        } catch (UnsupportedOperationException ex) {
            getMetadata().put(FILESYSTEM_STATE_KEY, filesystem);
        }
    }

    public String getFile(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        return getFilesystemState().get(path);
    }

    public List<String> listFiles() {
        return new ArrayList<>(getFilesystemState().keySet());
    }

    public List<Attachment> getAttachments() {
        List<Attachment> attachments = this.<List<Attachment>>value(ATTACHMENTS_KEY).orElse(null);
        if (attachments != null && !attachments.isEmpty()) {
            return attachments;
        }
        Object fromMetadata = getMetadata().get(ATTACHMENTS_KEY);
        if (fromMetadata instanceof List<?> rawList) {
            List<Attachment> casted = new ArrayList<>();
            for (Object item : rawList) {
                if (item instanceof Attachment attachment) {
                    casted.add(attachment);
                }
            }
            if (!casted.isEmpty()) {
                return casted;
            }
        }
        return attachments != null ? attachments : new ArrayList<>();
    }

    public void setAttachments(List<Attachment> attachments) {
        List<Attachment> copied = attachments == null ? new ArrayList<>() : new ArrayList<>(attachments);
        try {
            this.data().put(ATTACHMENTS_KEY, copied);
        } catch (UnsupportedOperationException ex) {
            getMetadata().put(ATTACHMENTS_KEY, copied);
        }
    }

    public void addAttachment(Attachment attachment) {
        if (attachment == null) {
            return;
        }
        List<Attachment> attachments = new ArrayList<>(getAttachments());
        attachments.add(attachment);
        this.data().put(ATTACHMENTS_KEY, attachments);
    }

    public String getSessionId() {
        return this.<String>value(SESSION_ID_KEY).orElse(null);
    }
    
    public Long getUserId() {
        return this.<Long>value(USER_ID_KEY).orElse(null);
    }
    
    public List<String> getKnowledgeBaseIds() {
        return this.<List<String>>value(KB_IDS_KEY).orElse(new ArrayList<>());
    }

     public String getNextAction() {
        return this.<String>value(NEXT_ACTION_KEY).orElse("end");
    }
    
    public void setNextAction(String action) {
        this.data().put(NEXT_ACTION_KEY, action);
    }

    public String getError() {
        String error = this.<String>value(ERROR_KEY).orElse(null);
        if (error == null || error.isBlank()) {
            Object metadataError = getMetadata().get(ERROR_KEY);
            return metadataError == null ? null : String.valueOf(metadataError);
        }
        return error;
    }
    
    public void setError(String error) {
        try {
            this.data().put(ERROR_KEY, error == null ? "" : error);
        } catch (UnsupportedOperationException ex) {
            try {
                getMetadata().put(ERROR_KEY, error == null ? "" : error);
            } catch (UnsupportedOperationException ignore) {
            }
        }
    }
    
    public Boolean getCompleted() {
        return this.<Boolean>value(COMPLETED_KEY).orElse(false);
    }
    
    public void setCompleted(boolean completed) {
        this.data().put(COMPLETED_KEY, completed);
    }
}
