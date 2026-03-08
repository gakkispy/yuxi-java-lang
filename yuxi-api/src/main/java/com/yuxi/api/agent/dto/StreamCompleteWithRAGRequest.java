package com.yuxi.api.agent.dto;

import java.io.Serializable;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Stream Complete With RAG Request
 * 
 * Streaming RAG-enhanced completion request with knowledge base retrieval.
 * Supports multiple knowledge bases, full conversation history, and SSE streaming.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StreamCompleteWithRAGRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    /**
     * Model provider (e.g., "openai", "deepseek")
     */
    private String provider;
    
    /**
     * Specific model name (e.g., "gpt-4-turbo", "deepseek-chat")
     */
    private String model;
    
    /**
     * Conversation messages (supports multi-turn dialogue)
     */
    private List<LLMMessage> messages;
    
    /**
     * Knowledge base IDs for retrieval (supports multiple KBs)
     */
    private List<String> knowledgeBaseIds;
    
    /**
     * Sampling temperature (0.0 - 2.0)
     */
    private Double temperature;
    
    /**
     * Maximum tokens to generate
     */
    private Integer maxTokens;
    
    /**
     * Top-K for vector retrieval (default: 10)
     */
    @Builder.Default
    private Integer topK = 10;
    
    /**
     * Session ID for conversation tracking and state persistence
     */
    private String sessionId;

    /**
     * Target agent ID (e.g., chatbot, deep_agent, reporter)
     */
    private String agentId;

    /**
     * Optional thread attachments propagated from chat-service
     */
    private List<Attachment> attachments;
}
