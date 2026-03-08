package com.yuxi.knowledgeservice.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.knowledgeservice.config.KnowledgeEmbeddingConfig;
import com.yuxi.knowledgeservice.config.KnowledgeMilvusConfig;

import io.milvus.client.MilvusServiceClient;
import io.milvus.param.ConnectParam;
import io.milvus.param.R;
import io.milvus.param.collection.FlushParam;
import io.milvus.param.collection.HasCollectionParam;
import io.milvus.param.dml.DeleteParam;
import io.milvus.param.dml.InsertParam;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class MilvusDocumentVectorService {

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
            log.warn("Milvus insert client init failed: {}", exception.getMessage());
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
            log.warn("Failed to close Milvus insert client: {}", exception.getMessage());
        }
    }

    public int indexDocument(String dbId, String fileId, String fileName, byte[] contentBytes) {
        if (milvusClient == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Milvus client is not available");
        }

        String collectionName = "kb_" + dbId.replace('-', '_');
        ensureCollectionExists(collectionName);

        String content = decodeContent(contentBytes);
        List<String> chunks = chunkText(content, 800, 120);

        if (chunks.isEmpty()) {
            chunks = List.of(fileName == null ? "" : fileName);
        }

        List<InsertParam.Field> fields = buildInsertFields(fileId, fileName, chunks);
        InsertParam insertParam = InsertParam.newBuilder()
            .withDatabaseName(milvusConfig.getDatabase())
            .withCollectionName(collectionName)
            .withFields(fields)
            .build();

        R<?> insertResult = milvusClient.insert(insertParam);
        if (insertResult.getStatus() != 0) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Milvus insert failed: " + insertResult.getMessage());
        }

        FlushParam flushParam = FlushParam.newBuilder()
            .withDatabaseName(milvusConfig.getDatabase())
            .addCollectionName(collectionName)
            .withSyncFlush(Boolean.TRUE)
            .build();
        R<?> flushResult = milvusClient.flush(flushParam);
        if (flushResult.getStatus() != 0) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Milvus flush failed: " + flushResult.getMessage());
        }

        return chunks.size();
    }

    public void deleteDocumentVectors(String dbId, String fileId) {
        if (milvusClient == null) {
            return;
        }

        String collectionName = "kb_" + dbId.replace('-', '_');
        if (!hasCollection(collectionName)) {
            return;
        }

        String escapedFileId = fileId.replace("\"", "\\\"");
        DeleteParam deleteParam = DeleteParam.newBuilder()
            .withCollectionName(collectionName)
            .withExpr("file_id == \"" + escapedFileId + "\"")
            .build();
        R<?> deleteResult = milvusClient.delete(deleteParam);
        if (deleteResult.getStatus() != 0) {
            log.warn("Milvus delete vectors failed for fileId={}: {}", fileId, deleteResult.getMessage());
        }
    }

    private void ensureCollectionExists(String collectionName) {
        if (!hasCollection(collectionName)) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                "Milvus collection not found for knowledge base: " + collectionName);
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

    private List<InsertParam.Field> buildInsertFields(String fileId, String fileName, List<String> chunks) {
        List<String> ids = new ArrayList<>();
        List<String> contentList = new ArrayList<>();
        List<String> sourceList = new ArrayList<>();
        List<String> chunkIdList = new ArrayList<>();
        List<String> fileIdList = new ArrayList<>();
        List<Long> chunkIndexList = new ArrayList<>();
        List<List<Float>> embeddingList = new ArrayList<>();

        for (int i = 0; i < chunks.size(); i++) {
            String chunk = chunks.get(i);
            String chunkId = fileId + "_" + i;

            ids.add(chunkId);
            contentList.add(truncate(chunk, 65535));
            sourceList.add(truncate(fileName == null ? "" : fileName, 500));
            chunkIdList.add(chunkId);
            fileIdList.add(truncate(fileId, 100));
            chunkIndexList.add((long) i);
            embeddingList.add(generateEmbedding(chunk));
        }

        List<InsertParam.Field> fields = new ArrayList<>();
        fields.add(new InsertParam.Field("id", ids));
        fields.add(new InsertParam.Field("content", contentList));
        fields.add(new InsertParam.Field("source", sourceList));
        fields.add(new InsertParam.Field("chunk_id", chunkIdList));
        fields.add(new InsertParam.Field("file_id", fileIdList));
        fields.add(new InsertParam.Field("chunk_index", chunkIndexList));
        fields.add(new InsertParam.Field("embedding", embeddingList));
        return fields;
    }

    private List<Float> generateEmbedding(String text) {
        if (embeddingConfig.isEnabled()
                && embeddingConfig.getApiUrl() != null
                && !embeddingConfig.getApiUrl().isBlank()) {
            try {
                return generateEmbeddingFromHttp(text);
            } catch (Exception exception) {
                log.warn("Embedding API failed for indexing, fallback deterministic: {}", exception.getMessage());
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
            .timeout(Duration.ofMillis(embeddingConfig.getTimeoutMs()))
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

    private List<String> chunkText(String text, int chunkSize, int overlap) {
        if (text == null || text.isBlank()) {
            return new ArrayList<>();
        }

        String normalized = text.replace("\r\n", "\n");
        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < normalized.length()) {
            int end = Math.min(start + chunkSize, normalized.length());
            String chunk = normalized.substring(start, end).trim();
            if (!chunk.isEmpty()) {
                chunks.add(chunk);
            }
            if (end >= normalized.length()) {
                break;
            }
            start = Math.max(start + 1, end - overlap);
        }
        return chunks;
    }

    private String decodeContent(byte[] contentBytes) {
        if (contentBytes == null || contentBytes.length == 0) {
            return "";
        }
        String text = new String(contentBytes, StandardCharsets.UTF_8);
        String cleaned = text.replaceAll("\\u0000", " ");
        return truncate(cleaned, 200_000);
    }

    private String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength);
    }
}
