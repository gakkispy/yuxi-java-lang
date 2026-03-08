/*
 * @Date: 2026-02-03 11:10:36
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-12 14:43:55
 * @FilePath: /Yuxi-Know/java/yuxi-api/src/main/java/com/yuxi/api/agent/dto/CompleteWithRAGRequest.java
 */
package com.yuxi.api.agent.dto;

import java.io.Serializable;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Complete With RAG Request
 * 
 * RAG-enhanced completion request with knowledge base retrieval.
 * Supports multiple knowledge bases and full conversation history.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompleteWithRAGRequest implements Serializable {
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
     * Stop sequences
     */
    private List<String> stop;
}
