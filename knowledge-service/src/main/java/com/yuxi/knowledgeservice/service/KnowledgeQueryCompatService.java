package com.yuxi.knowledgeservice.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.knowledgeservice.config.KnowledgeEmbeddingConfig;
import com.yuxi.knowledgeservice.config.KnowledgeMilvusConfig;
import com.yuxi.knowledgeservice.dto.FileInfoDto;
import com.yuxi.knowledgeservice.entity.DocumentFile;
import com.yuxi.knowledgeservice.repository.DocumentFileRepository;

import io.milvus.client.MilvusServiceClient;
import io.milvus.grpc.SearchResults;
import io.milvus.param.ConnectParam;
import io.milvus.param.MetricType;
import io.milvus.param.R;
import io.milvus.param.collection.HasCollectionParam;
import io.milvus.param.dml.SearchParam;
import io.milvus.response.SearchResultsWrapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class KnowledgeQueryCompatService {

    private final KnowledgeBaseService knowledgeBaseService;
    private final DocumentFileRepository documentFileRepository;
    private final DocumentFileService documentFileService;
    private final KnowledgeMilvusConfig milvusConfig;
    private final KnowledgeEmbeddingConfig embeddingConfig;
    private final ObjectMapper objectMapper;

    private MilvusServiceClient milvusClient;

    @PostConstruct
    public void init() {
        if (!milvusConfig.isEnabled()) {
            return;
        }

        try {
            ConnectParam connectParam = ConnectParam.newBuilder()
                .withUri(milvusConfig.getUri())
                .withToken(milvusConfig.getToken())
                .withDatabaseName(milvusConfig.getDatabase())
                .withConnectTimeout(milvusConfig.getConnectTimeoutMs(), TimeUnit.MILLISECONDS)
                .build();
            milvusClient = new MilvusServiceClient(connectParam);
        } catch (Exception exception) {
            log.warn("Milvus query client init failed, metadata fallback only: {}", exception.getMessage());
            milvusClient = null;
        }
    }

    @PreDestroy
    public void cleanup() {
        if (milvusClient == null) {
            return;
        }
        try {
            milvusClient.close();
        } catch (Exception exception) {
            log.warn("Failed to close Milvus query client: {}", exception.getMessage());
        }
    }

    public Map<String, Object> query(String dbId, Integer userId, String query, Map<String, Object> meta) {
        knowledgeBaseService.getKnowledgeBase(dbId, userId);

        String normalizedQuery = query == null ? "" : query.toLowerCase(Locale.ROOT);
        int topK = extractTopK(meta);

        try {
            List<Map<String, Object>> vectorHits = vectorSearch(dbId, query, topK);
            if (!vectorHits.isEmpty()) {
                Map<String, Object> result = new HashMap<>();
                result.put("query", query);
                result.put("db_id", dbId);
                result.put("hits", vectorHits);
                result.put("count", vectorHits.size());
                result.put("message", "Vector query success");
                result.put("mode", "vector");
                return result;
            }
        } catch (Exception exception) {
            log.warn("Vector query failed, fallback to metadata: dbId={}, error={}", dbId, exception.getMessage());
        }

        List<DocumentFile> files = documentFileRepository.findByDbId(dbId);
        List<Map<String, Object>> matches = new ArrayList<>();

        for (DocumentFile file : files) {
            int score = scoreFile(file, normalizedQuery);
            if (score <= 0 && !normalizedQuery.isBlank()) {
                continue;
            }

            Map<String, Object> hit = new HashMap<>();
            hit.put("file_id", file.getFileId());
            hit.put("file_name", file.getFileName());
            hit.put("status", file.getStatus());
            hit.put("score", score == 0 ? 1 : score);
            hit.put("parser_type", file.getParserType());
            matches.add(hit);
        }

        matches.sort((a, b) -> Integer.compare((Integer) b.get("score"), (Integer) a.get("score")));
        if (matches.size() > topK) {
            matches = new ArrayList<>(matches.subList(0, topK));
        }

        Map<String, Object> result = new HashMap<>();
        result.put("query", query);
        result.put("db_id", dbId);
        result.put("hits", matches);
        result.put("count", matches.size());
        result.put("message", matches.isEmpty() ? "No relevant documents found" : "Query success");
        result.put("mode", "metadata_fallback");
        return result;
    }

    public Map<String, Object> getQueryParams(String dbId, Integer userId) {
        Map<String, Object> saved = knowledgeBaseService.getQueryParams(dbId, userId);

        List<Map<String, Object>> options = new ArrayList<>();
        options.add(option("top_k", "Top K", "number", saved.getOrDefault("top_k", 10), "Top results count"));
        options.add(option("keyword_weight", "Keyword Weight", "number", saved.getOrDefault("keyword_weight", 1.0), "Keyword matching weight"));
        options.add(option("rerank_enabled", "Rerank Enabled", "boolean", saved.getOrDefault("rerank_enabled", false), "Reserved compatibility field"));

        Map<String, Object> params = new HashMap<>();
        params.put("kb_type", "milvus");
        params.put("options", options);
        return params;
    }

    public void updateQueryParams(String dbId, Integer userId, Map<String, Object> params) {
        knowledgeBaseService.updateQueryParams(dbId, userId, params);
    }

    public List<String> generateSampleQuestions(String dbId, Integer userId, int count) {
        knowledgeBaseService.getKnowledgeBase(dbId, userId);

        List<DocumentFile> files = documentFileRepository.findByDbId(dbId);
        List<String> questions = new ArrayList<>();

        for (DocumentFile file : files) {
            if (questions.size() >= count) {
                break;
            }
            String fileName = file.getFileName();
            questions.add("\"" + fileName + "\" 主要讲了什么内容？");
            if (questions.size() >= count) {
                break;
            }
            questions.add("请总结 \"" + fileName + "\" 的核心要点。");
        }

        while (questions.size() < count) {
            questions.add("这个知识库中有哪些可用文档可以回答我的问题？");
        }

        List<String> finalQuestions = new ArrayList<>(questions.subList(0, count));
        knowledgeBaseService.updateSampleQuestions(dbId, userId, finalQuestions);
        return finalQuestions;
    }

    public List<String> getSampleQuestions(String dbId, Integer userId) {
        return knowledgeBaseService.getSampleQuestions(dbId, userId);
    }

    public Map<String, Object> getEmbeddingModelStatus(String modelId) {
        String configuredModel = embeddingConfig.getModel();
        String targetModel = (modelId == null || modelId.isBlank()) ? configuredModel : modelId;

        if (!embeddingConfig.isEnabled()) {
            return Map.of(
                "model_id", targetModel,
                "status", "disabled",
                "message", "knowledge.embedding.enabled=false"
            );
        }

        if (embeddingConfig.getApiUrl() == null || embeddingConfig.getApiUrl().isBlank()) {
            return Map.of(
                "model_id", targetModel,
                "status", "unavailable",
                "message", "embedding api-url is empty"
            );
        }

        try {
            List<Float> vector = generateEmbeddingFromHttp("embedding status check");
            return Map.of(
                "model_id", targetModel,
                "status", "available",
                "dimension", vector.size(),
                "message", "连接正常"
            );
        } catch (Exception exception) {
            return Map.of(
                "model_id", targetModel,
                "status", "unavailable",
                "message", exception.getMessage()
            );
        }
    }

    public Map<String, Object> getAllEmbeddingModelsStatus() {
        Map<String, Object> current = getEmbeddingModelStatus(embeddingConfig.getModel());
        return Map.of(
            "models", Map.of(Objects.toString(current.get("model_id"), ""), current),
            "total", 1,
            "available", "available".equals(current.get("status")) ? 1 : 0
        );
    }

    public List<Map<String, Object>> previewDatabaseFiles(String dbId, Integer userId, int limit) {
        knowledgeBaseService.getKnowledgeBase(dbId, userId);
        List<DocumentFile> files = documentFileRepository.findByDbId(dbId);

        List<Map<String, Object>> result = new ArrayList<>();
        int count = Math.min(limit, files.size());
        for (int i = 0; i < count; i++) {
            FileInfoDto dto = documentFileService.getFile(dbId, files.get(i).getFileId(), userId);
            Map<String, Object> item = new HashMap<>();
            item.put("file_id", dto.getFileId());
            item.put("filename", dto.getFileName());
            item.put("status", dto.getStatus());
            result.add(item);
        }
        return result;
    }

    private int scoreFile(DocumentFile file, String query) {
        if (query == null || query.isBlank()) {
            return 1;
        }

        int score = 0;
        String fileName = file.getFileName() == null ? "" : file.getFileName().toLowerCase(Locale.ROOT);
        String parserType = file.getParserType() == null ? "" : file.getParserType().toLowerCase(Locale.ROOT);
        String status = file.getStatus() == null ? "" : file.getStatus().toLowerCase(Locale.ROOT);

        if (fileName.contains(query)) {
            score += 10;
        }
        if (parserType.contains(query)) {
            score += 5;
        }
        if (status.contains(query)) {
            score += 2;
        }

        return score;
    }

    private int extractTopK(Map<String, Object> meta) {
        if (meta == null) {
            return 10;
        }

        Object topK = meta.get("top_k");
        if (topK instanceof Number number) {
            int value = number.intValue();
            return Math.max(1, Math.min(50, value));
        }
        return 10;
    }

    private Map<String, Object> option(String key, String label, String type, Object defaultValue, String description) {
        Map<String, Object> option = new HashMap<>();
        option.put("key", key);
        option.put("label", label);
        option.put("type", type);
        option.put("default", defaultValue);
        option.put("description", description);
        return option;
    }

    private List<Map<String, Object>> vectorSearch(String dbId, String queryText, int topK) {
        if (milvusClient == null || queryText == null || queryText.isBlank()) {
            return List.of();
        }

        String collectionName = "kb_" + dbId.replace('-', '_');
        if (!hasCollection(collectionName)) {
            return List.of();
        }

        List<Float> vector = generateEmbedding(queryText);
        String searchParams = "{\"nprobe\":10}";
        SearchParam param = SearchParam.newBuilder()
            .withDatabaseName(milvusConfig.getDatabase())
            .withCollectionName(collectionName)
            .withMetricType(MetricType.valueOf(milvusConfig.getMetricType()))
            .withVectorFieldName("embedding")
            .withTopK(topK)
            .withVectors(Collections.singletonList(vector))
            .withOutFields(List.of("content", "source", "file_id", "chunk_id", "chunk_index"))
            .withParams(searchParams)
            .build();

        R<SearchResults> searchResult = milvusClient.search(param);
        if (searchResult.getStatus() != 0 || searchResult.getData() == null) {
            throw new RuntimeException("Milvus search failed: " + searchResult.getMessage());
        }

        SearchResultsWrapper wrapper = new SearchResultsWrapper(searchResult.getData().getResults());
        List<SearchResultsWrapper.IDScore> idScores = wrapper.getIDScore(0);
        List<Map<String, Object>> hits = new ArrayList<>();

        for (int i = 0; i < idScores.size(); i++) {
            SearchResultsWrapper.IDScore idScore = idScores.get(i);
            Map<String, Object> hit = new HashMap<>();
            hit.put("id", idScore.getStrID());
            hit.put("score", idScore.getScore());
            hit.put("content", extractField(wrapper, "content", i));
            hit.put("source", extractField(wrapper, "source", i));
            hit.put("file_id", extractField(wrapper, "file_id", i));
            hit.put("chunk_id", extractField(wrapper, "chunk_id", i));
            hit.put("chunk_index", extractField(wrapper, "chunk_index", i));
            hits.add(hit);
        }

        return hits;
    }

    private Object extractField(SearchResultsWrapper wrapper, String field, int index) {
        try {
            List<?> data = wrapper.getFieldData(field, 0);
            if (data == null || index >= data.size()) {
                return null;
            }
            return data.get(index);
        } catch (Exception exception) {
            return null;
        }
    }

    private boolean hasCollection(String collectionName) {
        HasCollectionParam hasCollectionParam = HasCollectionParam.newBuilder()
            .withDatabaseName(milvusConfig.getDatabase())
            .withCollectionName(collectionName)
            .build();
        R<Boolean> hasResult = milvusClient.hasCollection(hasCollectionParam);
        return hasResult.getStatus() == 0 && Boolean.TRUE.equals(hasResult.getData());
    }

    private List<Float> generateEmbedding(String text) {
        if (embeddingConfig.isEnabled()
                && embeddingConfig.getApiUrl() != null
                && !embeddingConfig.getApiUrl().isBlank()) {
            try {
                return generateEmbeddingFromHttp(text);
            } catch (Exception exception) {
                log.warn("Embedding API failed, fallback to deterministic embedding: {}", exception.getMessage());
            }
        }
        return generateDeterministicEmbedding(text);
    }

    private List<Float> generateEmbeddingFromHttp(String text) throws Exception {
        HttpClient client = HttpClient.newBuilder().build();
        Map<String, Object> payload = new HashMap<>();
        payload.put("model", embeddingConfig.getModel());
        payload.put("input", text);
        String body = objectMapper.writeValueAsString(payload);
        String embeddingUrl = resolveEmbeddingUrl(embeddingConfig.getApiUrl());

        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
            .uri(URI.create(embeddingUrl))
            .header("Content-Type", "application/json")
            .timeout(java.time.Duration.ofMillis(embeddingConfig.getTimeoutMs()))
            .POST(HttpRequest.BodyPublishers.ofString(body));

        if (embeddingConfig.getApiKey() != null && !embeddingConfig.getApiKey().isBlank()) {
            requestBuilder.header("Authorization", "Bearer " + embeddingConfig.getApiKey());
        }

        HttpResponse<String> response = client.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new RuntimeException("Embedding API status=" + response.statusCode());
        }

        JsonNode root = objectMapper.readTree(response.body());
        JsonNode embeddingNode = extractEmbeddingNode(root);
        if (!embeddingNode.isArray() || embeddingNode.isEmpty()) {
            throw new RuntimeException("Embedding API returned empty embedding");
        }

        List<Float> vector = new ArrayList<>();
        for (JsonNode value : embeddingNode) {
            vector.add((float) value.asDouble());
        }

        return normalizeDimension(vector, milvusConfig.getEmbeddingDimension());
    }

    private String resolveEmbeddingUrl(String configuredUrl) {
        String url = configuredUrl == null ? "" : configuredUrl.trim();
        if (url.isEmpty()) {
            return url;
        }
        String lower = url.toLowerCase();
        if (lower.endsWith("/embeddings") || lower.endsWith("/api/embed")) {
            return url;
        }
        if (url.endsWith("/")) {
            return url + "embeddings";
        }
        return url + "/embeddings";
    }

    private JsonNode extractEmbeddingNode(JsonNode root) {
        JsonNode openAiStyle = root.path("data").path(0).path("embedding");
        if (openAiStyle.isArray() && !openAiStyle.isEmpty()) {
            return openAiStyle;
        }

        JsonNode ollamaBatch = root.path("embeddings");
        if (ollamaBatch.isArray() && !ollamaBatch.isEmpty() && ollamaBatch.get(0).isArray()) {
            return ollamaBatch.get(0);
        }

        JsonNode singleEmbedding = root.path("embedding");
        if (singleEmbedding.isArray() && !singleEmbedding.isEmpty()) {
            return singleEmbedding;
        }

        return openAiStyle;
    }

    private List<Float> generateDeterministicEmbedding(String text) {
        int dim = milvusConfig.getEmbeddingDimension();
        Random random = new Random(Objects.toString(text, "").hashCode());
        List<Float> vector = new ArrayList<>();
        for (int i = 0; i < dim; i++) {
            vector.add((random.nextFloat() * 2f) - 1f);
        }
        return vector;
    }

    private List<Float> normalizeDimension(List<Float> vector, int targetDim) {
        if (vector.size() == targetDim) {
            return vector;
        }

        List<Float> normalized = new ArrayList<>(targetDim);
        for (int i = 0; i < targetDim; i++) {
            normalized.add(i < vector.size() ? vector.get(i) : 0f);
        }
        return normalized;
    }
}
