package com.yuxi.taskservice.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations.TypedTuple;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.taskservice.entity.Task;
import com.yuxi.taskservice.repository.TaskRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class TaskQueueWorker {

    private static final String TASK_QUEUE_KEY = "task:queue";

    private final StringRedisTemplate redisTemplate;
    private final TaskRepository taskRepository;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    @Value("${task.executor.enabled:true}")
    private boolean workerEnabled;

    @Value("${task.executor.batch-size:1}")
    private int batchSize;

    @Value("${task.executor.knowledge-base-url:http://localhost:8084}")
    private String knowledgeBaseUrl;

    @Scheduled(fixedDelayString = "${task.executor.poll-delay-ms:2000}")
    public void pollAndExecute() {
        if (!workerEnabled) {
            return;
        }

        int rounds = Math.max(batchSize, 1);
        for (int i = 0; i < rounds; i++) {
            String taskId = pollNextTaskId();
            if (taskId == null) {
                return;
            }

            try {
                executeTask(taskId);
            } catch (Exception exception) {
                log.error("Task execution crashed: taskId={}", taskId, exception);
                markTaskFailed(taskId, "Task execution crashed: " + exception.getMessage());
            }
        }
    }

    private String pollNextTaskId() {
        try {
            Set<TypedTuple<String>> tuples = redisTemplate.opsForZSet().rangeWithScores(TASK_QUEUE_KEY, 0, 0);
            if (tuples == null || tuples.isEmpty()) {
                return null;
            }

            TypedTuple<String> tuple = tuples.iterator().next();
            String taskId = tuple.getValue();
            if (taskId == null || taskId.isBlank()) {
                return null;
            }

            long dueAt = tuple.getScore() == null ? 0L : tuple.getScore().longValue();
            if (dueAt > System.currentTimeMillis()) {
                return null;
            }

            Long removed = redisTemplate.opsForZSet().remove(TASK_QUEUE_KEY, taskId);
            if (removed == null || removed == 0) {
                return null;
            }
            return taskId;
        } catch (Exception exception) {
            log.error("Failed to poll task from queue", exception);
            return null;
        }
    }

    @Transactional
    protected void executeTask(String taskId) {
        Task task = taskRepository.findById(taskId).orElse(null);
        if (task == null) {
            log.warn("Queued task not found in DB: taskId={}", taskId);
            return;
        }

        if (!"pending".equals(task.getStatus())) {
            log.info("Skip non-pending queued task: taskId={}, status={}", taskId, task.getStatus());
            return;
        }

        if (Boolean.TRUE.equals(task.getCancelRequested())) {
            markTaskCancelled(taskId, "Task cancelled before execution");
            return;
        }

        task.setStatus("running");
        task.setStartedAt(LocalDateTime.now());
        task.setProgress(5);
        task.setMessage("[initializing] Task execution started");
        taskRepository.save(task);

        if (cancelIfRequested(task.getId(), "Task cancelled before task-type dispatch")) {
            return;
        }

        if ("document_parse".equals(task.getTaskType())) {
            executeDocumentParse(task);
            return;
        }

        if ("knowledge_parse".equals(task.getTaskType())) {
            executeKnowledgeBatch(task, "parse");
            return;
        }

        if ("knowledge_index".equals(task.getTaskType())) {
            executeKnowledgeBatch(task, "index");
            return;
        }

        if ("knowledge_ingest".equals(task.getTaskType())) {
            executeKnowledgeIngest(task);
            return;
        }

        markTaskFailed(taskId, "Unsupported task type: " + task.getTaskType());
    }

    private void executeDocumentParse(Task task) {
        try {
            if (cancelIfRequested(task.getId(), "Task cancelled before parse execution")) {
                return;
            }

            Map<String, String> params = objectMapper.readValue(
                task.getParams() == null ? "{}" : task.getParams(),
                new TypeReference<Map<String, String>>() {}
            );

            String dbId = params.get("dbId");
            String fileId = params.get("fileId");
            if (fileId == null || fileId.isBlank()) {
                fileId = params.get("filePath");
            }
            String parserType = params.getOrDefault("parserType", "default");

            if (dbId == null || dbId.isBlank() || fileId == null || fileId.isBlank()) {
                markTaskFailed(task.getId(), "Missing required params: dbId/fileId");
                return;
            }

            log.info("Worker executing document parse: task_id={}, db_id={}, file_id={}",
                task.getId(), dbId, fileId);

            updateTaskProgress(task.getId(), 30, "[executing] Calling knowledge-service parse endpoint");

            String endpoint = knowledgeBaseUrl + "/api/knowledge/databases/" + dbId + "/documents/parse";
            Map<String, Object> body = Map.of(
                "fileIds", List.of(fileId),
                "params", Map.of("parser_type", parserType)
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("x-user-id", String.valueOf(task.getUserId()));

            ResponseEntity<String> response = restTemplate.postForEntity(
                endpoint,
                new HttpEntity<>(body, headers),
                String.class
            );

            updateTaskProgress(task.getId(), 80, "[validating] Parse request finished, validating result");

            if (!response.getStatusCode().is2xxSuccessful()) {
                markTaskFailed(task.getId(), "Knowledge parse HTTP failed: " + response.getStatusCode());
                return;
            }

            String responseBody = response.getBody() == null ? "" : response.getBody();
            JsonNode root = objectMapper.readTree(responseBody);
            int code = root.path("code").asInt(500);
            int failed = root.path("data").path("failed").asInt(0);
            if (code != 200 || failed > 0) {
                markTaskFailed(task.getId(), "Knowledge parse failed: code=" + code + ", failed=" + failed);
                return;
            }

            if (cancelIfRequested(task.getId(), "Task cancelled after parse execution")) {
                return;
            }

            completeTask(
                task,
                "Document parse completed",
                buildStandardResult("document_parse", responseBody, List.of(fileId))
            );

        } catch (Exception exception) {
            markTaskFailed(task.getId(), "Document parse execution failed: " + exception.getMessage());
        }
    }

    private void executeKnowledgeBatch(Task task, String mode) {
        try {
            if (cancelIfRequested(task.getId(), "Task cancelled before " + mode + " execution")) {
                return;
            }

            Map<String, String> params = objectMapper.readValue(
                task.getParams() == null ? "{}" : task.getParams(),
                new TypeReference<Map<String, String>>() {}
            );

            String dbId = params.get("dbId");
            if (dbId == null || dbId.isBlank()) {
                markTaskFailed(task.getId(), "Missing required param: dbId");
                return;
            }

            List<String> fileIds = extractFileIds(params);
            if (fileIds.isEmpty()) {
                markTaskFailed(task.getId(), "Missing required param: fileIds/fileId");
                return;
            }

            log.info("Worker executing knowledge batch: task_id={}, mode={}, db_id={}, file_id={}",
                task.getId(), mode, dbId, fileIds.get(0));

            updateTaskProgress(task.getId(), 30, "[executing] Calling knowledge-service " + mode + " endpoint");

            String endpoint = knowledgeBaseUrl + "/api/knowledge/databases/" + dbId + "/documents/" + mode;
            Map<String, Object> body = Map.of(
                "fileIds", fileIds,
                "params", Map.of()
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("x-user-id", String.valueOf(task.getUserId()));

            ResponseEntity<String> response = restTemplate.postForEntity(
                endpoint,
                new HttpEntity<>(body, headers),
                String.class
            );

            updateTaskProgress(task.getId(), 80, "[validating] " + mode + " request finished, validating result");

            if (!response.getStatusCode().is2xxSuccessful()) {
                markTaskFailed(task.getId(), "Knowledge " + mode + " HTTP failed: " + response.getStatusCode());
                return;
            }

            String responseBody = response.getBody() == null ? "" : response.getBody();
            JsonNode root = objectMapper.readTree(responseBody);
            int code = root.path("code").asInt(500);
            int failed = root.path("data").path("failed").asInt(0);
            if (code != 200 || failed > 0) {
                markTaskFailed(task.getId(), "Knowledge " + mode + " failed: code=" + code + ", failed=" + failed);
                return;
            }

            if (cancelIfRequested(task.getId(), "Task cancelled after " + mode + " execution")) {
                return;
            }

            completeTask(
                task,
                "Knowledge " + mode + " completed",
                buildStandardResult("knowledge_" + mode, responseBody, fileIds)
            );
        } catch (Exception exception) {
            markTaskFailed(task.getId(), "Knowledge " + mode + " execution failed: " + exception.getMessage());
        }
    }

    private void executeKnowledgeIngest(Task task) {
        try {
            if (cancelIfRequested(task.getId(), "Task cancelled before ingest execution")) {
                return;
            }

            Map<String, String> params = objectMapper.readValue(
                task.getParams() == null ? "{}" : task.getParams(),
                new TypeReference<Map<String, String>>() {}
            );

            String dbId = params.get("dbId");
            if (dbId == null || dbId.isBlank()) {
                markTaskFailed(task.getId(), "Missing required param: dbId");
                return;
            }

            List<String> items = extractFileIds(params);
            if (items.isEmpty()) {
                markTaskFailed(task.getId(), "Missing required param: items/fileIds/fileId");
                return;
            }

            log.info("Worker executing knowledge ingest: task_id={}, db_id={}, file_id={}",
                task.getId(), dbId, items.get(0));

            updateTaskProgress(task.getId(), 30, "[executing] Calling knowledge-service ingest endpoint");

            String parserType = params.getOrDefault("parserType", "default");
            String endpoint = knowledgeBaseUrl + "/api/knowledge/databases/" + dbId + "/documents";
            Map<String, Object> body = Map.of(
                "items", items,
                "params", Map.of(
                    "content_type", "file",
                    "auto_index", true,
                    "parser_type", parserType
                )
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("x-user-id", String.valueOf(task.getUserId()));

            ResponseEntity<String> response = restTemplate.postForEntity(
                endpoint,
                new HttpEntity<>(body, headers),
                String.class
            );

            updateTaskProgress(task.getId(), 80, "[validating] Ingest request finished, validating result");

            if (!response.getStatusCode().is2xxSuccessful()) {
                markTaskFailed(task.getId(), "Knowledge ingest HTTP failed: " + response.getStatusCode());
                return;
            }

            String responseBody = response.getBody() == null ? "" : response.getBody();
            JsonNode root = objectMapper.readTree(responseBody);
            int code = root.path("code").asInt(500);
            int failed = root.path("data").path("failed").asInt(0);
            if (code != 200 || failed > 0) {
                markTaskFailed(task.getId(), "Knowledge ingest failed: code=" + code + ", failed=" + failed);
                return;
            }

            if (cancelIfRequested(task.getId(), "Task cancelled after ingest execution")) {
                return;
            }

            completeTask(
                task,
                "Knowledge ingest completed",
                buildStandardResult("knowledge_ingest", responseBody, items)
            );
        } catch (Exception exception) {
            markTaskFailed(task.getId(), "Knowledge ingest execution failed: " + exception.getMessage());
        }
    }

    @Transactional
    protected void completeTask(Task task, String completedMessage, String resultJson) {
        Task latest = taskRepository.findById(task.getId()).orElse(task);
        latest.setStatus("completed");
        latest.setCompletedAt(LocalDateTime.now());
        latest.setProgress(100);
        latest.setMessage("[completed] " + completedMessage);
        latest.setResult(resultJson);
        latest.setError(null);
        taskRepository.save(latest);
    }

    private String buildStandardResult(String taskType, String responseBody, List<String> fallbackItemIds) {
        try {
            JsonNode root = objectMapper.readTree(responseBody == null ? "{}" : responseBody);
            JsonNode data = root.path("data");

            int total = readInt(data, "total", fallbackItemIds == null ? 0 : fallbackItemIds.size());
            int failed = readInt(data, "failed", 0);
            int succeeded = readInt(data, "success", Math.max(0, total - failed));

            List<Map<String, Object>> items = extractItems(data.path("items"));
            if (items.isEmpty() && fallbackItemIds != null) {
                for (String itemId : fallbackItemIds) {
                    Map<String, Object> normalized = new HashMap<>();
                    normalized.put("file_id", itemId);
                    normalized.put("status", failed > 0 ? "unknown" : "completed");
                    normalized.put("stage", failed > 0 ? "validating" : "completed");
                    normalized.put("error", null);
                    normalized.put("chunk_count", 0);
                    items.add(normalized);
                }
            }

            Map<String, Object> standard = new HashMap<>();
            standard.put("task_type", taskType);
            standard.put("success", root.path("code").asInt(500) == 200 && failed == 0);
            standard.put("total", total);
            standard.put("succeeded", succeeded);
            standard.put("failed", failed);
            standard.put("items", items);

            return objectMapper.writeValueAsString(standard);
        } catch (Exception exception) {
            Map<String, Object> fallback = new HashMap<>();
            fallback.put("task_type", taskType);
            fallback.put("success", false);
            fallback.put("error", "Failed to normalize result: " + exception.getMessage());
            fallback.put("raw", responseBody);
            try {
                return objectMapper.writeValueAsString(fallback);
            } catch (Exception ignored) {
                return "{\"task_type\":\"" + taskType + "\",\"success\":false}";
            }
        }
    }

    private List<Map<String, Object>> extractItems(JsonNode itemsNode) {
        List<Map<String, Object>> items = new ArrayList<>();
        if (!itemsNode.isArray()) {
            return items;
        }

        for (JsonNode node : itemsNode) {
            Map<String, Object> normalized = new HashMap<>();
            normalized.put("file_id", firstText(node, null, "file_id", "fileId", "id", "item", "documentId"));
            normalized.put("status", firstText(node, "completed", "status", "state", "result"));
            normalized.put("stage", firstText(node, "completed", "stage", "phase"));
            normalized.put("error", firstText(node, null, "error", "error_message", "message"));
            normalized.put("chunk_count", firstInt(node, "chunk_count", "chunkCount", "chunks", 0));
            items.add(normalized);
        }

        return items;
    }

    private int readInt(JsonNode node, String field, int defaultValue) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? defaultValue : value.asInt(defaultValue);
    }

    private String firstText(JsonNode node, String defaultValue, String... fields) {
        for (String field : fields) {
            String value = textOrNull(node.path(field));
            if (value != null) {
                return value;
            }
        }
        return defaultValue;
    }

    private int firstInt(JsonNode node, String field1, String field2, String field3, int defaultValue) {
        JsonNode value1 = node.path(field1);
        if (!value1.isMissingNode() && !value1.isNull()) {
            return value1.asInt(defaultValue);
        }

        JsonNode value2 = node.path(field2);
        if (!value2.isMissingNode() && !value2.isNull()) {
            return value2.asInt(defaultValue);
        }

        JsonNode value3 = node.path(field3);
        if (!value3.isMissingNode() && !value3.isNull()) {
            return value3.asInt(defaultValue);
        }

        return defaultValue;
    }

    private String textOrNull(JsonNode node) {
        if (node.isMissingNode() || node.isNull()) {
            return null;
        }
        String text = node.asText();
        return text == null || text.isBlank() ? null : text;
    }

    private List<String> extractFileIds(Map<String, String> params) {
        List<String> fileIds = new ArrayList<>();
        String fileIdsRaw = params.get("fileIds");
        if (fileIdsRaw != null && !fileIdsRaw.isBlank()) {
            fileIds.addAll(
                List.of(fileIdsRaw.split(",")).stream()
                    .map(String::trim)
                    .filter(value -> !value.isBlank())
                    .collect(Collectors.toList())
            );
        }

        String single = params.get("fileId");
        if ((single == null || single.isBlank()) && params.get("filePath") != null) {
            single = params.get("filePath");
        }
        if (single != null && !single.isBlank()) {
            fileIds.add(single.trim());
        }

        return fileIds.stream().distinct().collect(Collectors.toList());
    }

    @Transactional
    protected void updateTaskProgress(String taskId, int progress, String message) {
        Task task = taskRepository.findById(taskId).orElse(null);
        if (task == null) {
            return;
        }
        if ("cancelled".equals(task.getStatus())) {
            return;
        }
        task.setProgress(progress);
        task.setMessage(message);
        taskRepository.save(task);
    }

    @Transactional
    protected boolean cancelIfRequested(String taskId, String reason) {
        Task task = taskRepository.findById(taskId).orElse(null);
        if (task == null) {
            return false;
        }

        if (!Boolean.TRUE.equals(task.getCancelRequested())) {
            return false;
        }

        if ("completed".equals(task.getStatus()) || "failed".equals(task.getStatus()) || "cancelled".equals(task.getStatus())) {
            return true;
        }

        markTaskCancelled(taskId, reason);
        return true;
    }

    @Transactional
    protected void markTaskCancelled(String taskId, String message) {
        Task task = taskRepository.findById(taskId).orElse(null);
        if (task == null) {
            return;
        }

        if ("completed".equals(task.getStatus()) || "failed".equals(task.getStatus()) || "cancelled".equals(task.getStatus())) {
            return;
        }

        task.setStatus("cancelled");
        task.setCompletedAt(LocalDateTime.now());
        task.setMessage("[cancelled] " + message);
        taskRepository.save(task);
        log.info("Task cancelled cooperatively: taskId={}, reason={}", taskId, message);
    }

    @Transactional
    protected void markTaskFailed(String taskId, String error) {
        Task task = taskRepository.findById(taskId).orElse(null);
        if (task == null) {
            return;
        }
        if ("cancelled".equals(task.getStatus()) || Boolean.TRUE.equals(task.getCancelRequested())) {
            log.info("Skip marking task failed because cancellation is requested: taskId={}", taskId);
            return;
        }
        task.setStatus("failed");
        task.setCompletedAt(LocalDateTime.now());
        task.setProgress(100);
        task.setMessage("[failed] Task execution failed");
        task.setError(error);
        taskRepository.save(task);

        String dbId = null;
        String fileId = null;
        try {
            Map<String, String> params = objectMapper.readValue(
                task.getParams() == null ? "{}" : task.getParams(),
                new TypeReference<Map<String, String>>() {}
            );
            dbId = params.get("dbId");
            List<String> fileIds = extractFileIds(params);
            fileId = fileIds.isEmpty() ? null : fileIds.get(0);
        } catch (Exception ignored) {
        }

        log.warn("Task execution failed: task_id={}, db_id={}, file_id={}, error={}",
            taskId, dbId, fileId, error);
    }
}
