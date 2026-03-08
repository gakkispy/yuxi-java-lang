package com.yuxi.agentservice.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;

import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Service;

import com.theokanning.openai.embedding.EmbeddingRequest;
import com.theokanning.openai.service.OpenAiService;
import com.yuxi.agentservice.config.LLMConfig;
import com.yuxi.agentservice.config.RAGConfig;
import com.yuxi.api.knowledge.KnowledgeService;

import io.milvus.client.MilvusServiceClient;
import io.milvus.grpc.SearchResults;
import io.milvus.param.ConnectParam;
import io.milvus.param.R;
import io.milvus.param.collection.HasCollectionParam;
import io.milvus.param.dml.SearchParam;
import io.milvus.response.SearchResultsWrapper;
import lombok.extern.slf4j.Slf4j;

/**
 * RAG Service - Retrieval Augmented Generation
 * 
 * Implements vector-based retrieval using Milvus + OpenAI Embedding
 * 
 * Architecture:
 * 1. Query Embedding: Use OpenAI API to generate query vector
 * 2. Vector Search: Search Milvus collections for similar chunks
 * 3. Re-ranking (optional): Re-order results by relevance score
 * 4. Context Management: Truncate to fit within token limit
 * 
 * @author Yuxi-Know
 * @since 1.0.0
 */
@Slf4j
@Service
public class RAGService {

    private final RAGConfig ragConfig;
    private final LLMConfig llmConfig;
    
    @DubboReference(check = false)
    private KnowledgeService knowledgeService;
    
    private MilvusServiceClient milvusClient;
    private OpenAiService embeddingService;
    
    public RAGService(RAGConfig ragConfig, LLMConfig llmConfig) {
        this.ragConfig = ragConfig;
        this.llmConfig = llmConfig;
    }
    
    @PostConstruct
    public void init() {
        try {
            // Initialize Milvus client
            ConnectParam connectParam = ConnectParam.newBuilder()
                .withUri(ragConfig.getMilvus().getUri())
                .withToken(ragConfig.getMilvus().getToken())
                .withDatabaseName(ragConfig.getMilvus().getDatabase())
                .withConnectTimeout(ragConfig.getMilvus().getConnectTimeoutMs(), TimeUnit.MILLISECONDS)
                .build();
            
            milvusClient = new MilvusServiceClient(connectParam);
            log.info("Milvus client initialized: {}", ragConfig.getMilvus().getUri());
            
            // Initialize OpenAI embedding service
            LLMConfig.EmbeddingConfig embeddingConfig = llmConfig.getEmbedding();
            if (embeddingConfig != null && embeddingConfig.getApiKey() != null) {
                embeddingService = new OpenAiService(embeddingConfig.getApiKey());
                log.info("OpenAI embedding service initialized with model: {}", 
                    embeddingConfig.getModel());
            } else {
                log.warn("Embedding config not found, RAG retrieval will be disabled");
            }
            
        } catch (Exception e) {
            log.error("Failed to initialize RAGService", e);
        }
    }
    
    @PreDestroy
    public void cleanup() {
        if (milvusClient != null) {
            try {
                milvusClient.close();
                log.info("Milvus client closed");
            } catch (Exception e) {
                log.error("Error closing Milvus client", e);
            }
        }
    }
    
    /**
     * Retrieve relevant context from knowledge base
     * 
     * @param query Search query
     * @param knowledgeBaseIds Knowledge base IDs to search (db_id)
     * @param topK Number of results to retrieve
     * @return Retrieved contexts with content and scores
     */
    public List<Map<String, Object>> retrieveContext(String query, List<String> knowledgeBaseIds, int topK) {
        log.info("Retrieving context for query: {}, knowledgeBases: {}, topK: {}", 
            query, knowledgeBaseIds, topK);
        
        if (milvusClient == null || embeddingService == null) {
            log.warn("RAG service not initialized, returning empty results");
            return Collections.emptyList();
        }
        
        if (query == null || query.trim().isEmpty()) {
            log.warn("Empty query, returning empty results");
            return Collections.emptyList();
        }
        
        if (knowledgeBaseIds == null || knowledgeBaseIds.isEmpty()) {
            log.warn("No knowledge base IDs provided, returning empty results");
            return Collections.emptyList();
        }
        
        try {
            // 1. Generate query embedding
            List<Float> queryVector = generateEmbedding(query);
            if (queryVector == null || queryVector.isEmpty()) {
                log.error("Failed to generate query embedding");
                return Collections.emptyList();
            }
            
            // 2. Search each knowledge base collection
            List<Map<String, Object>> allResults = new ArrayList<>();
            
            for (String dbId : knowledgeBaseIds) {
                // LightRAG creates 3 collections per database: {db_id}_chunks, {db_id}_entities, {db_id}_relationships
                // We search the chunks collection which contains document content
                String collectionName = dbId + "_chunks";
                
                // Check if collection exists
                R<Boolean> hasCollectionR = milvusClient.hasCollection(
                    HasCollectionParam.newBuilder()
                        .withCollectionName(collectionName)
                        .build()
                );
                
                if (hasCollectionR.getStatus() != 0 || !hasCollectionR.getData()) {
                    log.warn("Collection {} does not exist, skipping", collectionName);
                    continue;
                }
                
                // Search the collection
                List<Map<String, Object>> results = searchCollection(collectionName, queryVector, topK);
                allResults.addAll(results);
            }
            
            // 3. Sort by score and limit to topK
            List<Map<String, Object>> sortedResults = allResults.stream()
                .sorted((a, b) -> {
                    Float scoreA = (Float) a.getOrDefault("score", 0.0f);
                    Float scoreB = (Float) b.getOrDefault("score", 0.0f);
                    return Float.compare(scoreB, scoreA); // Descending order
                })
                .limit(topK)
                .collect(Collectors.toList());
            
            // 4. Re-rank if enabled
            if (ragConfig.isRerankEnabled() && sortedResults.size() > 1) {
                sortedResults = rerankResults(query, sortedResults);
            }
            
            log.info("Retrieved {} contexts from {} knowledge bases", 
                sortedResults.size(), knowledgeBaseIds.size());
            
            return sortedResults;
            
        } catch (Exception e) {
            log.error("Error retrieving context", e);
            return Collections.emptyList();
        }
    }
    
    /**
     * Generate embedding vector for query text
     */
    private List<Float> generateEmbedding(String text) {
        try {
            LLMConfig.EmbeddingConfig config = llmConfig.getEmbedding();
            
            EmbeddingRequest embeddingRequest = EmbeddingRequest.builder()
                .model(config.getModel())
                .input(Collections.singletonList(text))
                .build();
            
            List<Double> embedding = embeddingService
                .createEmbeddings(embeddingRequest)
                .getData()
                .get(0)
                .getEmbedding();
            
            // Convert Double to Float for Milvus
            return embedding.stream()
                .map(Double::floatValue)
                .collect(Collectors.toList());
            
        } catch (Exception e) {
            log.error("Error generating embedding for text: {}", text, e);
            return null;
        }
    }
    
    /**
     * Search a Milvus collection for similar vectors
     */
    private List<Map<String, Object>> searchCollection(String collectionName, List<Float> queryVector, int topK) {
        try {
            // LightRAG chunks collection schema:
            // - id: primary key
            // - content: text content
            // - __vector__: embedding vector field
            // - metadata: JSON metadata
            
            SearchParam searchParam = SearchParam.newBuilder()
                .withCollectionName(collectionName)
                .withMetricType(io.milvus.param.MetricType.L2)
                .withVectorFieldName("__vector__")
                .withVectors(Collections.singletonList(queryVector))
                .withTopK(topK)
                .withOutFields(Arrays.asList("id", "content", "metadata"))
                .build();
            
            R<SearchResults> searchResultsR = milvusClient.search(searchParam);
            
            if (searchResultsR.getStatus() != 0) {
                log.error("Search failed for collection {}: {}", 
                    collectionName, searchResultsR.getMessage());
                return Collections.emptyList();
            }
            
            SearchResults searchResults = searchResultsR.getData();
            SearchResultsWrapper wrapper = new SearchResultsWrapper(searchResults.getResults());
            
            List<Map<String, Object>> results = new ArrayList<>();

            List<SearchResultsWrapper.IDScore> idScores = wrapper.getIDScore(0);
            
            for (int i = 0; i < wrapper.getRowRecords(0).size(); i++) {
                SearchResultsWrapper.IDScore idScore = idScores.get(i);
                
                Map<String, Object> resultMap = new HashMap<>();
                
                // Get fields
                Object content = wrapper.getFieldData("content", 0).get(i);
                Object metadata = wrapper.getFieldData("metadata", 0).get(i);
                
                resultMap.put("content", content != null ? content.toString() : "");
                resultMap.put("score", idScore.getScore());
                resultMap.put("id", idScore.getLongID());
                resultMap.put("collection", collectionName);
                
                if (metadata != null) {
                    resultMap.put("metadata", metadata);
                } else {
                    resultMap.put("metadata", new HashMap<>());
                }
                
                results.add(resultMap);
            }
            
            log.debug("Searched collection {}: found {} results", collectionName, results.size());
            return results;
            
        } catch (Exception e) {
            log.error("Error searching collection {}", collectionName, e);
            return Collections.emptyList();
        }
    }
    
    /**
     * Re-rank results for better relevance
     * 
     * Simple implementation using score normalization
     * TODO: Integrate BGE-reranker or similar models for production
     */
    private List<Map<String, Object>> rerankResults(String query, List<Map<String, Object>> results) {
        try {
            // Current implementation: simple score-based sorting (already done)
            // Future enhancement: use BGE-reranker model for semantic re-ranking
            
            log.debug("Re-ranking {} results (currently using score-based sorting)", results.size());
            
            // For now, just return the already-sorted results
            // TODO: Implement actual semantic re-ranking
            return results;
            
        } catch (Exception e) {
            log.error("Error re-ranking results", e);
            return results;
        }
    }
    
    /**
     * Build context string from retrieved results with token limit management
     */
    public String buildContextString(List<Map<String, Object>> results) {
        if (results == null || results.isEmpty()) {
            return "";
        }
        
        StringBuilder context = new StringBuilder();
        context.append("Retrieved Context:\n\n");
        
        int totalChars = context.length();
        int maxChars = ragConfig.getMaxContextTokens() * ragConfig.getCharsPerToken();
        
        for (int i = 0; i < results.size(); i++) {
            Map<String, Object> result = results.get(i);
            String content = (String) result.getOrDefault("content", "");
            Float score = (Float) result.getOrDefault("score", 0.0f);
            
            String entry = String.format("[%d] (Score: %.3f)\n%s\n\n", i + 1, score, content);
            
            // Check if adding this entry would exceed the token limit
            if (totalChars + entry.length() > maxChars) {
                log.warn("Context truncated at {} entries due to token limit", i);
                break;
            }
            
            context.append(entry);
            totalChars += entry.length();
        }
        
        return context.toString();
    }
    
    /**
     * Augment prompt with retrieved context
     */
    public String augmentPrompt(String originalPrompt, List<Map<String, Object>> contexts) {
        if (contexts == null || contexts.isEmpty()) {
            return originalPrompt;
        }
        
        String contextString = buildContextString(contexts);
        
        return String.format(
            "%s\n\nUser Question: %s\n\nPlease answer the question based on the provided context.",
            contextString,
            originalPrompt
        );
    }
}
