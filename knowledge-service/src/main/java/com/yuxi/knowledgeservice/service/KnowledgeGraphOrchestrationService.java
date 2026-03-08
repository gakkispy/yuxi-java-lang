package com.yuxi.knowledgeservice.service;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.yuxi.api.graph.GraphService;
import com.yuxi.api.graph.dto.CreateGraphRequest;
import com.yuxi.api.graph.dto.CreateGraphResponse;
import com.yuxi.api.graph.dto.QueryGraphRequest;
import com.yuxi.api.graph.dto.QueryGraphResponse;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.knowledgeservice.dto.KBResponseDto;
import com.yuxi.knowledgeservice.entity.DocumentFile;
import com.yuxi.knowledgeservice.repository.DocumentFileRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class KnowledgeGraphOrchestrationService {

    private static final String GRAPH_ID_KEY = "graph_id";

    private final KnowledgeBaseService knowledgeBaseService;
    private final DocumentFileRepository documentFileRepository;
    private final MinioService minioService;

    private final ConcurrentMap<String, Object> graphCreationLocks = new ConcurrentHashMap<>();

    @DubboReference(check = false, version = "1.0.0", group = "yuxi-know")
    private GraphService graphService;

    @Value("${knowledge.graph.sync-enabled:true}")
    private boolean graphSyncEnabled;

    @Value("${knowledge.graph.max-retries:3}")
    private int maxRetries;

    @Value("${knowledge.graph.retry-delay-ms:1000}")
    private long retryDelayMs;

    @Async
    public void triggerIncrementalBuildAsync(String dbId, String fileId) {
        if (!graphSyncEnabled) {
            return;
        }
        if (dbId == null || dbId.isBlank() || fileId == null || fileId.isBlank()) {
            return;
        }

        int retries = Math.max(1, maxRetries);
        for (int attempt = 1; attempt <= retries; attempt++) {
            try {
                syncDocumentToGraph(dbId, fileId);
                log.info("Graph incremental sync success: dbId={}, fileId={}, attempt={}", dbId, fileId, attempt);
                return;
            } catch (Exception exception) {
                log.warn("Graph incremental sync failed: dbId={}, fileId={}, attempt={}/{}, error={}",
                    dbId, fileId, attempt, retries, exception.getMessage());
                if (attempt == retries) {
                    log.error("Graph incremental sync exhausted retries: dbId={}, fileId={}", dbId, fileId, exception);
                    return;
                }
                sleep(retryDelayMs * attempt);
            }
        }
    }

    private void syncDocumentToGraph(String dbId, String fileId) {
        if (graphService == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "graph-service Dubbo reference unavailable");
        }

        KBResponseDto kb = knowledgeBaseService.getKnowledgeBase(dbId);
        DocumentFile file = documentFileRepository.findByDbIdAndFileId(dbId, fileId)
            .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));

        if (Boolean.TRUE.equals(file.getIsFolder())) {
            return;
        }

        String graphId = ensureGraphId(dbId, kb);
        String preview = loadPreview(file);
        String cypher = buildUpsertCypher(graphId, kb, file, preview);

        QueryGraphRequest request = new QueryGraphRequest();
        request.setGraphId(graphId);
        request.setCypherQuery(cypher);

        QueryGraphResponse response = graphService.queryGraph(request);
        if (response == null || response.getStatus() == null || response.getStatus().getCode() == null
            || response.getStatus().getCode() != 200) {
            String message = response != null && response.getStatus() != null
                ? response.getStatus().getMessage()
                : "empty graph query response";
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "graph upsert failed: " + message);
        }
    }

    private String ensureGraphId(String dbId, KBResponseDto kb) {
        String existing = extractGraphId(kb.getAdditionalParams());
        if (existing != null && !existing.isBlank()) {
            return existing;
        }

        Object lock = graphCreationLocks.computeIfAbsent(dbId, ignored -> new Object());
        synchronized (lock) {
            String mapped = knowledgeBaseService.getAdditionalParamAsString(dbId, GRAPH_ID_KEY);
            if (mapped != null && !mapped.isBlank()) {
                return mapped;
            }

            CreateGraphRequest create = new CreateGraphRequest();
            create.setKbId(dbId);
            create.setUserId(kb.getUserId());
            create.setName((kb.getName() == null || kb.getName().isBlank()) ? ("kb-" + dbId + "-graph") : (kb.getName() + "-graph"));
            create.setDescription("Auto-managed graph for knowledge base " + dbId);

            CreateGraphResponse response = graphService.createGraph(create);
            if (response == null || response.getStatus() == null || response.getStatus().getCode() == null
                || response.getStatus().getCode() != 200 || response.getGraphId() == null || response.getGraphId().isBlank()) {
                String message = response != null && response.getStatus() != null
                    ? response.getStatus().getMessage()
                    : "empty create graph response";
                throw new BusinessException(ErrorCode.SYSTEM_ERROR, "create graph failed: " + message);
            }

            knowledgeBaseService.upsertAdditionalParam(dbId, GRAPH_ID_KEY, response.getGraphId());
            return response.getGraphId();
        }
    }

    private String extractGraphId(Map<String, Object> additionalParams) {
        if (additionalParams == null) {
            return null;
        }
        Object graphId = additionalParams.get(GRAPH_ID_KEY);
        return graphId == null ? null : graphId.toString();
    }

    private String buildUpsertCypher(String graphId, KBResponseDto kb, DocumentFile file, String preview) {
        String safeGraphId = cypherString(graphId);
        String safeDbId = cypherString(kb.getDbId());
        String safeKbName = cypherString(kb.getName());
        String safeFileId = cypherString(file.getFileId());
        String safeFileName = cypherString(file.getFileName());
        String safeStatus = cypherString(file.getStatus());
        String safePreview = cypherString(trim(preview, 1200));

        return "MERGE (k:KnowledgeBase {graph_id:'" + safeGraphId + "', db_id:'" + safeDbId + "'}) "
            + "ON CREATE SET k.name='" + safeKbName + "', k.created_at=timestamp() "
            + "SET k.name='" + safeKbName + "', k.updated_at=timestamp() "
            + "MERGE (d:Document {graph_id:'" + safeGraphId + "', file_id:'" + safeFileId + "'}) "
            + "SET d.db_id='" + safeDbId + "', d.file_name='" + safeFileName + "', d.status='" + safeStatus + "', "
            + "d.preview='" + safePreview + "', d.updated_at=timestamp() "
            + "MERGE (k)-[r:HAS_DOCUMENT {graph_id:'" + safeGraphId + "'}]->(d) "
            + "SET r.updated_at=timestamp() "
            + "RETURN k, d, r";
    }

    private String loadPreview(DocumentFile file) {
        String contentPath = (file.getMarkdownFilePath() != null && !file.getMarkdownFilePath().isBlank())
            ? file.getMarkdownFilePath()
            : file.getFilePath();

        if (contentPath == null || contentPath.isBlank()) {
            return "";
        }

        try (InputStream inputStream = minioService.downloadFile(contentPath)) {
            byte[] bytes = readAllBytes(inputStream);
            String raw = new String(bytes, StandardCharsets.UTF_8);
            return raw.replaceAll("\\s+", " ").trim();
        } catch (Exception exception) {
            log.warn("Failed to read preview for graph sync, fileId={}, error={}", file.getFileId(), exception.getMessage());
            return "";
        }
    }

    private byte[] readAllBytes(InputStream inputStream) {
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = inputStream.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to read file bytes");
        }
    }

    private String trim(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        if (value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen);
    }

    private String cypherString(String value) {
        if (value == null) {
            return "";
        }
        return value
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\r", " ")
            .replace("\n", " ");
    }

    private void sleep(long delayMs) {
        if (delayMs <= 0) {
            return;
        }
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
        }
    }
}
