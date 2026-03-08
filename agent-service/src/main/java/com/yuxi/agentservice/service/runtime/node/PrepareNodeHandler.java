package com.yuxi.agentservice.service.runtime.node;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.yuxi.agentservice.config.RAGConfig;
import com.yuxi.agentservice.middleware.RuntimeMetadataKeys;
import com.yuxi.agentservice.service.RAGService;
import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class PrepareNodeHandler {

    private static final String SYSTEM_PROMPT_TEMPLATE =
        "你是一个智能助手，请根据以下上下文回答用户的问题。\n\n" +
        "上下文信息:\n%s\n\n" +
        "如果上下文不包含相关信息，请礼貌地告知用户，并基于你的知识回答。";

    private final RAGService ragService;
    private final RAGConfig ragConfig;

    public ChatbotState handle(ChatbotState state) {
        log.info("prepareNode - session: {}, knowledgeBases: {}",
            state.getSessionId(), state.getKnowledgeBaseIds());

        try {
            String customSystemPrompt = firstNonBlank(
                getStringMetadata(state, RuntimeMetadataKeys.RUNTIME_SYSTEM_PROMPT),
                getStringMetadata(state, RuntimeMetadataKeys.SYSTEM_PROMPT)
            );

            String userQuery = getLastUserMessage(state.getMessages());
            if (userQuery == null || userQuery.isBlank()) {
                log.warn("No user message found, skipping RAG");
                if (customSystemPrompt != null && !customSystemPrompt.isBlank()) {
                    state.getMessages().add(0, SystemMessage.from(customSystemPrompt));
                }
                return state;
            }

            if (state.getKnowledgeBaseIds() == null || state.getKnowledgeBaseIds().isEmpty()) {
                log.info("No knowledge bases configured, skipping RAG retrieval");
                if (customSystemPrompt != null && !customSystemPrompt.isBlank()) {
                    state.getMessages().add(0, SystemMessage.from(customSystemPrompt));
                }
                return state;
            }

            int topK = ragConfig.getTopK();
            List<Map<String, Object>> ragResults = ragService.retrieveContext(
                userQuery,
                state.getKnowledgeBaseIds(),
                topK
            );

            if (ragResults == null || ragResults.isEmpty()) {
                log.warn("No RAG results retrieved");
                state.getMetadata().put("rag_results_count", 0);
                if (customSystemPrompt != null && !customSystemPrompt.isBlank()) {
                    state.getMessages().add(0, SystemMessage.from(customSystemPrompt));
                }
                return state;
            }

            String context = ragService.buildContextString(ragResults);

            if (!context.isBlank()) {
                String ragSystemMessage = String.format(SYSTEM_PROMPT_TEMPLATE, context);
                String systemMessage = customSystemPrompt != null && !customSystemPrompt.isBlank()
                    ? customSystemPrompt + "\n\n" + ragSystemMessage
                    : ragSystemMessage;
                state.getMessages().add(0, SystemMessage.from(systemMessage));

                state.getMetadata().put("rag_context_length", context.length());
                state.getMetadata().put("rag_results_count", ragResults.size());
            } else if (customSystemPrompt != null && !customSystemPrompt.isBlank()) {
                state.getMessages().add(0, SystemMessage.from(customSystemPrompt));
            }

            state.getMetadata().put("rag_timestamp", Instant.now().toEpochMilli());
            log.info("Prepared RAG context from {} results ({} chars)", ragResults.size(), context.length());

        } catch (Exception e) {
            log.error("Error in prepareNode", e);
            state.setError("RAG preparation failed: " + e.getMessage());
        }

        return state;
    }

    private String getLastUserMessage(List<ChatMessage> messages) {
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (messages.get(i) instanceof UserMessage um) {
                return um.singleText();
            }
        }
        return null;
    }

    private String getStringMetadata(ChatbotState state, String key) {
        if (state == null || state.getMetadata() == null) {
            return null;
        }
        Object value = state.getMetadata().get(key);
        return value != null ? String.valueOf(value) : null;
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }
}
