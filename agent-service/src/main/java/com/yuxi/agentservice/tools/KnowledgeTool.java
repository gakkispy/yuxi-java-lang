package com.yuxi.agentservice.tools;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.yuxi.agentservice.config.RAGConfig;
import com.yuxi.agentservice.service.RAGService;

import dev.langchain4j.agent.tool.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Knowledge Tool - Query knowledge base using RAG
 * 
 * Phase 2 Step 10: Tool Integration
 * Integrates with RAGService for vector retrieval
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Deprecated(since = "2026-03-05", forRemoval = false)
public class KnowledgeTool {
    
    private final RAGService ragService;
    private final RAGConfig ragConfig;
    
    /**
     * Search knowledge base with semantic search
     * 
     * @param query Search query
     * @param knowledgeBaseIds Comma-separated knowledge base IDs (optional)
     * @return Formatted search results with context
     */
    @Tool("Search knowledge base for relevant information. Use this when user asks about specific documents or topics stored in the knowledge base.")
    public String searchKnowledge(String query, String knowledgeBaseIds) {
        log.info("KnowledgeTool.searchKnowledge: query={}, kbIds={}", query, knowledgeBaseIds);
        
        try {
            // Parse knowledge base IDs
            List<String> kbIdList = new ArrayList<>();
            if (knowledgeBaseIds != null && !knowledgeBaseIds.isBlank()) {
                kbIdList = List.of(knowledgeBaseIds.split(","));
            }
            
            // Retrieve context from RAG service
            List<Map<String, Object>> ragResults = ragService.retrieveContext(
                query,
                kbIdList,
                ragConfig.getTopK()
            );
            
            // Format results
            if (ragResults.isEmpty()) {
                return "No relevant information found in the knowledge base for query: " + query;
            }
            
            StringBuilder resultBuilder = new StringBuilder();
            resultBuilder.append("Found ").append(ragResults.size()).append(" relevant documents:\n\n");
            
            for (int i = 0; i < ragResults.size(); i++) {
                Map<String, Object> result = ragResults.get(i);
                resultBuilder.append(String.format("[%d] %s\n", i + 1, result.get("content")));
                resultBuilder.append(String.format("    Source: %s\n", result.getOrDefault("source", "Unknown")));
                resultBuilder.append(String.format("    Score: %.2f\n\n", result.getOrDefault("score", 0.0)));
            }
            
            return resultBuilder.toString();
            
        } catch (Exception e) {
            log.error("Error searching knowledge base", e);
            return "Error searching knowledge base: " + e.getMessage();
        }
    }
    
    /**
     * Get simple context (for internal use by prepare node)
     */
    public String getContextString(String query, List<String> knowledgeBaseIds) {
        List<Map<String, Object>> ragResults = ragService.retrieveContext(
            query,
            knowledgeBaseIds,
            ragConfig.getTopK()
        );
        return ragService.buildContextString(ragResults);
    }

    public Map<String, Object> getMetadata() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("id", "knowledge_search");
        metadata.put("name", "knowledge_search");
        metadata.put("description", "Search knowledge base for relevant information");
        metadata.put("parameters", Map.of(
            "query", "Query text",
            "knowledgeBaseId", "Optional knowledge base id",
            "topK", "Top K results"
        ));
        return metadata;
    }

    public Map<String, Object> search(String query, String knowledgeBaseId, int topK) {
        Map<String, Object> result = new HashMap<>();
        List<String> kbIds = new ArrayList<>();
        if (knowledgeBaseId != null && !knowledgeBaseId.isBlank()) {
            kbIds = List.of(knowledgeBaseId);
        }

        List<Map<String, Object>> ragResults = ragService.retrieveContext(query, kbIds, topK);
        result.put("query", query);
        result.put("knowledgeBaseId", knowledgeBaseId);
        result.put("topK", topK);
        result.put("results", ragResults);
        result.put("output", ragService.buildContextString(ragResults));
        return result;
    }
}
