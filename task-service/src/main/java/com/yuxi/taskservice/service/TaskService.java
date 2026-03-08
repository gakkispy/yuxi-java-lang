package com.yuxi.taskservice.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.common.util.IdGenerator;
import com.yuxi.taskservice.dto.CreateTaskRequest;
import com.yuxi.taskservice.dto.TaskReplayAuditDto;
import com.yuxi.taskservice.dto.TaskStatusDto;
import com.yuxi.taskservice.dto.UpdateTaskStatusRequest;
import com.yuxi.taskservice.entity.Task;
import com.yuxi.taskservice.entity.TaskReplayAudit;
import com.yuxi.taskservice.repository.TaskReplayAuditRepository;
import com.yuxi.taskservice.repository.TaskRepository;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Task Service
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class TaskService {
    
    private final TaskRepository taskRepository;
    private final TaskReplayAuditRepository taskReplayAuditRepository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meterRegistry;

    @Value("${task.timeout.defaultSeconds:3600}")
    private int defaultTimeoutSeconds;

    @Value("${task.timeout.by-type.document_parse:900}")
    private int documentParseTimeoutSeconds;

    @Value("${task.timeout.by-type.knowledge_parse:1800}")
    private int knowledgeParseTimeoutSeconds;

    @Value("${task.timeout.by-type.knowledge_index:2400}")
    private int knowledgeIndexTimeoutSeconds;

    @Value("${task.timeout.by-type.knowledge_ingest:1200}")
    private int knowledgeIngestTimeoutSeconds;

    @Value("${task.retry.max-retries.default:3}")
    private int defaultMaxRetries;

    @Value("${task.retry.max-retries.document_parse:2}")
    private int documentParseMaxRetries;

    @Value("${task.retry.max-retries.knowledge_parse:3}")
    private int knowledgeParseMaxRetries;

    @Value("${task.retry.max-retries.knowledge_index:4}")
    private int knowledgeIndexMaxRetries;

    @Value("${task.retry.max-retries.knowledge_ingest:2}")
    private int knowledgeIngestMaxRetries;

    @Value("${task.retry.backoff-seconds.default:2}")
    private int defaultBackoffSeconds;

    @Value("${task.retry.backoff-seconds.document_parse:2}")
    private int documentParseBackoffSeconds;

    @Value("${task.retry.backoff-seconds.knowledge_parse:3}")
    private int knowledgeParseBackoffSeconds;

    @Value("${task.retry.backoff-seconds.knowledge_index:4}")
    private int knowledgeIndexBackoffSeconds;

    @Value("${task.retry.backoff-seconds.knowledge_ingest:3}")
    private int knowledgeIngestBackoffSeconds;

    private static final String TASK_QUEUE_KEY = "task:queue";
    private static final String TASK_PROGRESS_PREFIX = "task:progress:";

    private static final String METRIC_QUEUE_DEPTH = "task.queue.depth";
    private static final String METRIC_RUNNING_COUNT = "task.running.count";
    private static final String METRIC_FAILED_RATE = "task.failed.rate";
    private static final String METRIC_AVG_DURATION_SECONDS = "task.duration.avg.seconds";

    @PostConstruct
    void registerMetrics() {
        meterRegistry.gauge(METRIC_QUEUE_DEPTH, this, TaskService::queueDepthGauge);
        meterRegistry.gauge(METRIC_RUNNING_COUNT, this, TaskService::runningCountGauge);
        meterRegistry.gauge(METRIC_FAILED_RATE, this, TaskService::failedRateGauge);
        meterRegistry.gauge(METRIC_AVG_DURATION_SECONDS, this, TaskService::averageDurationGauge);
    }
    
    /**
     * Create task
     */
    @Transactional
    public TaskStatusDto createTask(CreateTaskRequest request) {
        String taskId = IdGenerator.uuid();
        
        Task task = new Task();
        task.setId(taskId);
        task.setTaskType(request.getTaskType());
        task.setStatus("pending");
        task.setProgress(0);
        task.setUserId(request.getUserId());
        task.setPriority(request.getPriority() != null ? request.getPriority() : 5);
        task.setCancelRequested(false);
        task.setMaxRetries(resolveMaxRetries(task.getTaskType()));
        task.setTimeoutSeconds(resolveTimeoutSeconds(task.getTaskType()));
        
        // Convert params to JSON
        if (request.getParams() != null) {
            try {
                task.setParams(objectMapper.writeValueAsString(request.getParams()));
            } catch (Exception e) {
                throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to serialize params");
            }
        }
        
        task = taskRepository.save(task);
        
        // Add to Redis queue for processing
        addToQueue(taskId, 0L);
        
        String dbId = request.getParams() == null ? null : request.getParams().get("dbId");
        String fileId = extractFileIdFromParamMap(request.getParams());
        log.info("Task created: task_id={}, task_type={}, user_id={}, db_id={}, file_id={}",
            taskId, request.getTaskType(), request.getUserId(), dbId, fileId);
        
        return toDto(task);
    }
    
    /**
     * Get task status
     */
    public TaskStatusDto getTask(String taskId) {
        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new BusinessException(ErrorCode.TASK_NOT_FOUND));
        return toDto(task);
    }
    
    /**
     * List tasks with filters
     */
    public PageResponse<TaskStatusDto> listTasks(PageRequest pageRequest, 
                                                  String status, 
                                                  Integer userId, 
                                                  String taskType) {
        Pageable pageable = pageRequest.toPageable();
        Page<Task> page = taskRepository.searchTasks(status, userId, taskType, pageable);
        
        return PageResponse.<TaskStatusDto>builder()
            .items(page.getContent().stream().map(this::toDto).toList())
            .total(page.getTotalElements())
            .page(page.getNumber() + 1)
            .pageSize(page.getSize())
            .totalPages(page.getTotalPages())
            .build();
    }
    
    /**
     * Cancel task
     */
    @Transactional
    public boolean cancelTask(String taskId) {
        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new BusinessException(ErrorCode.TASK_NOT_FOUND));

        String previousStatus = task.getStatus();
        
        if ("completed".equals(previousStatus) || "cancelled".equals(previousStatus) || "failed".equals(previousStatus)) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, 
                "Cannot cancel task in " + previousStatus + " status");
        }

        task.setCancelRequested(true);

        if ("pending".equals(previousStatus)) {
            task.setStatus("cancelled");
            task.setCompletedAt(LocalDateTime.now());
            task.setMessage("[cancelled] Task cancelled by user before execution");
        } else {
            task.setMessage("[cancel_requested] Cancellation requested by user");
        }
        
        taskRepository.save(task);
        
        // Remove from queue if task was pending before cancellation
        if ("pending".equals(previousStatus)) {
            removeFromQueue(taskId);
        }
        
        log.info("Task cancellation requested: task_id={}, previous_status={}", taskId, previousStatus);
        return true;
    }
    
    /**
     * Delete task
     */
    @Transactional
    public void deleteTask(String taskId) {
        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new BusinessException(ErrorCode.TASK_NOT_FOUND));
        
        // Can only delete completed, failed, or cancelled tasks
        if (!"completed".equals(task.getStatus()) && 
            !"failed".equals(task.getStatus()) && 
            !"cancelled".equals(task.getStatus())) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, 
                "Can only delete completed, failed, or cancelled tasks");
        }
        
        taskRepository.delete(task);
        log.info("Task deleted: task_id={}", taskId);
    }
    
    /**
     * Update task status (internal use by task executors)
     */
    @Transactional
    public TaskStatusDto updateTaskStatus(String taskId, UpdateTaskStatusRequest request) {
        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new BusinessException(ErrorCode.TASK_NOT_FOUND));
        
        if (request.getStatus() != null) {
            task.setStatus(request.getStatus());
            
            // Set timestamps based on status
            if ("running".equals(request.getStatus()) && task.getStartedAt() == null) {
                task.setStartedAt(LocalDateTime.now());
            } else if (("completed".equals(request.getStatus()) || 
                       "failed".equals(request.getStatus())) && 
                       task.getCompletedAt() == null) {
                task.setCompletedAt(LocalDateTime.now());
            }
        }
        
        if (request.getProgress() != null) {
            task.setProgress(request.getProgress());
        }
        
        if (request.getMessage() != null) {
            task.setMessage(request.getMessage());
        }
        
        if (request.getResult() != null) {
            task.setResult(request.getResult());
        }
        
        if (request.getError() != null) {
            task.setError(request.getError());
        }
        
        task = taskRepository.save(task);
        
        // Publish progress to Redis for streaming
        publishProgress(taskId, task.getProgress(), task.getMessage());
        
        log.info("Task status updated: task_id={}, status={}, progress={}", 
            taskId, task.getStatus(), task.getProgress());
        
        return toDto(task);
    }
    
    /**
     * Retry a failed task. Resets it to pending and increments retryCount.
     * Returns false if the task has already exhausted its retries.
     */
    @Transactional
    public boolean retryTask(String taskId) {
        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new BusinessException(ErrorCode.TASK_NOT_FOUND));

        if (!"failed".equals(task.getStatus()) && !"cancelled".equals(task.getStatus())) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS,
                "Only failed or cancelled tasks can be retried");
        }
        int maxRetries = task.getMaxRetries() != null ? task.getMaxRetries() : 3;
        int retryCount = task.getRetryCount() != null ? task.getRetryCount() : 0;
        if (retryCount >= maxRetries) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS,
                "Task has reached maximum retries (" + maxRetries + ")");
        }

        int nextAttempt = retryCount + 1;
        long backoffSeconds = calculateBackoffSeconds(task.getTaskType(), nextAttempt);

        task.setStatus("pending");
        task.setCancelRequested(false);
        task.setRetryCount(nextAttempt);
        task.setStartedAt(null);
        task.setCompletedAt(null);
        task.setError(null);
        task.setProgress(0);
        task.setMessage("[retrying] Retry #" + nextAttempt + " scheduled in " + backoffSeconds + "s");
        taskRepository.save(task);

        addToQueue(taskId, TimeUnit.SECONDS.toMillis(backoffSeconds));
        log.info("Task retried: task_id={}, task_type={}, attempt={}/{}, backoff={}s",
            taskId, task.getTaskType(), nextAttempt, maxRetries, backoffSeconds);
        return true;
    }

    public PageResponse<TaskStatusDto> listFailedTasks(PageRequest pageRequest, String taskType, Integer hours) {
        Pageable pageable = pageRequest.toPageable();
        LocalDateTime fromTime = buildFromTime(hours);
        Page<Task> page;
        if (fromTime == null && (taskType == null || taskType.isBlank())) {
            page = taskRepository.searchFailedTasks(pageable);
        } else if (fromTime == null) {
            page = taskRepository.searchFailedTasksByType(taskType, pageable);
        } else if (taskType == null || taskType.isBlank()) {
            page = taskRepository.searchFailedTasksSince(fromTime, pageable);
        } else {
            page = taskRepository.searchFailedTasksByTypeSince(taskType, fromTime, pageable);
        }

        return PageResponse.<TaskStatusDto>builder()
            .items(page.getContent().stream().map(this::toDto).toList())
            .total(page.getTotalElements())
            .page(page.getNumber() + 1)
            .pageSize(page.getSize())
            .totalPages(page.getTotalPages())
            .build();
    }

    @Transactional
    public Map<String, Object> replayFailedTasks(String taskType, Integer hours, Integer limit, Boolean dryRun) {
        int replayLimit = limit == null ? 20 : Math.max(1, Math.min(limit, 200));
        boolean dryRunEnabled = Boolean.TRUE.equals(dryRun);
        LocalDateTime fromTime = buildFromTime(hours);
        Pageable replayPageable = org.springframework.data.domain.PageRequest.of(0, replayLimit);
        List<Task> candidates;
        if (fromTime == null && (taskType == null || taskType.isBlank())) {
            candidates = taskRepository.findFailedTasksForReplay(replayPageable);
        } else if (fromTime == null) {
            candidates = taskRepository.findFailedTasksForReplayByType(taskType, replayPageable);
        } else if (taskType == null || taskType.isBlank()) {
            candidates = taskRepository.findFailedTasksForReplaySince(fromTime, replayPageable);
        } else {
            candidates = taskRepository.findFailedTasksForReplayByTypeSince(taskType, fromTime, replayPageable);
        }

        int eligible = 0;
        int skipped = 0;
        int succeeded = 0;
        int failed = 0;
        List<String> candidateIds = new ArrayList<>();
        List<String> replayedTaskIds = new ArrayList<>();
        Map<String, Integer> reasonSummary = new LinkedHashMap<>();
        for (Task candidate : candidates) {
            candidateIds.add(candidate.getId());
            ReplayEligibility eligibilityResult = evaluateReplayEligibility(candidate);
            if (!eligibilityResult.eligible()) {
                skipped++;
                increaseReason(reasonSummary, eligibilityResult.reason());
                continue;
            }
            eligible++;
            if (dryRunEnabled) {
                increaseReason(reasonSummary, "eligible");
                continue;
            }
            try {
                retryTask(candidate.getId());
                succeeded++;
                replayedTaskIds.add(candidate.getId());
                increaseReason(reasonSummary, "replayed");
            } catch (Exception exception) {
                failed++;
                String reason = classifyReplayFailureReason(exception);
                increaseReason(reasonSummary, reason);
                log.warn("Failed to replay task: task_id={}, task_type={}, reason={}",
                    candidate.getId(), candidate.getTaskType(), exception.getMessage());
            }
        }

        TaskReplayAudit audit = new TaskReplayAudit();
        audit.setId(IdGenerator.uuid());
        audit.setTaskTypeFilter(taskType);
        audit.setHoursFilter(hours);
        audit.setLimitRequested(replayLimit);
        audit.setDryRun(dryRunEnabled);
        audit.setSelectedCount(candidates.size());
        audit.setEligibleCount(eligible);
        audit.setSkippedCount(skipped);
        audit.setSucceededCount(succeeded);
        audit.setFailedCount(failed);
            audit.setReasonSummary(reasonSummary);
            audit.setCandidateTaskIds(candidateIds);
            audit.setReplayedTaskIds(replayedTaskIds);
        audit = taskReplayAuditRepository.save(audit);

        Map<String, Object> result = new HashMap<>();
        result.put("auditId", audit.getId());
        result.put("dryRun", dryRunEnabled);
        result.put("requested", replayLimit);
        result.put("selected", candidates.size());
        result.put("eligible", eligible);
        result.put("skipped", skipped);
        result.put("succeeded", succeeded);
        result.put("failed", failed);
        result.put("reasonSummary", reasonSummary);
        result.put("candidateTaskIds", candidateIds);
        result.put("replayedTaskIds", replayedTaskIds);
        result.put("taskType", taskType);
        result.put("hours", hours);
        return result;
    }

    public PageResponse<TaskReplayAuditDto> listReplayAudits(PageRequest pageRequest,
                                                             String taskType,
                                                             Integer hours,
                                                             Boolean dryRun) {
        Pageable pageable = pageRequest.toPageable();
        LocalDateTime fromTime = buildFromTime(hours);
        boolean hasTaskType = taskType != null && !taskType.isBlank();
        boolean hasDryRun = dryRun != null;

        Page<TaskReplayAudit> page;
        if (!hasTaskType && fromTime == null && !hasDryRun) {
            page = taskReplayAuditRepository.findAllByOrderByCreatedAtDesc(pageable);
        } else if (hasTaskType && fromTime == null && !hasDryRun) {
            page = taskReplayAuditRepository.findByTaskTypeFilterOrderByCreatedAtDesc(taskType, pageable);
        } else if (!hasTaskType && fromTime != null && !hasDryRun) {
            page = taskReplayAuditRepository.findByCreatedAtGreaterThanEqualOrderByCreatedAtDesc(fromTime, pageable);
        } else if (hasTaskType && fromTime != null && !hasDryRun) {
            page = taskReplayAuditRepository.findByTaskTypeFilterAndCreatedAtGreaterThanEqualOrderByCreatedAtDesc(taskType, fromTime, pageable);
        } else if (!hasTaskType && fromTime == null) {
            page = taskReplayAuditRepository.findByDryRunOrderByCreatedAtDesc(dryRun, pageable);
        } else if (hasTaskType && fromTime == null) {
            page = taskReplayAuditRepository.findByTaskTypeFilterAndDryRunOrderByCreatedAtDesc(taskType, dryRun, pageable);
        } else if (!hasTaskType) {
            page = taskReplayAuditRepository.findByCreatedAtGreaterThanEqualAndDryRunOrderByCreatedAtDesc(fromTime, dryRun, pageable);
        } else {
            page = taskReplayAuditRepository.findByTaskTypeFilterAndCreatedAtGreaterThanEqualAndDryRunOrderByCreatedAtDesc(taskType, fromTime, dryRun, pageable);
        }

        return PageResponse.<TaskReplayAuditDto>builder()
            .items(page.getContent().stream().map(this::toReplayAuditDto).toList())
            .total(page.getTotalElements())
            .page(page.getNumber() + 1)
            .pageSize(page.getSize())
            .totalPages(page.getTotalPages())
            .build();
    }

    /**
     * Scheduled check: mark running tasks that have exceeded their timeout as failed.
     * Runs every 5 minutes.
     */
    @Scheduled(fixedDelayString = "${task.timeout.scan-interval-ms:300000}")
    @Transactional
    public void timeoutStaleTasks() {
        int minTimeoutSeconds = resolveMinimumTimeoutSeconds();
        LocalDateTime cutoff = LocalDateTime.now().minusSeconds(minTimeoutSeconds);
        List<Task> staleTasks = taskRepository.findByStatusAndStartedAtBefore("running", cutoff);
        if (staleTasks.isEmpty()) return;

        log.warn("Timing out {} stale running task(s)", staleTasks.size());
        for (Task task : staleTasks) {
            // Respect per-task override if set
            int timeout = task.getTimeoutSeconds() != null ? task.getTimeoutSeconds() : defaultTimeoutSeconds;
            LocalDateTime taskCutoff = LocalDateTime.now().minusSeconds(timeout);
            if (task.getStartedAt() != null && task.getStartedAt().isBefore(taskCutoff)) {
                task.setStatus("failed");
                task.setCompletedAt(LocalDateTime.now());
                task.setError("Task timed out after " + timeout + " seconds");
                taskRepository.save(task);
                log.warn("Task timed out: task_id={}, started_at={}", task.getId(), task.getStartedAt());
            }
        }
    }

    /**
     * Get active task count
     */
    public long getActiveTaskCount() {
        return taskRepository.countByStatus("running");
    }
    
    /**
     * Get user's active task count
     */
    public long getUserActiveTaskCount(Integer userId) {
        return taskRepository.countByStatusAndUserId("running", userId);
    }

    public Map<String, Object> getOperationalMetrics() {
        Map<String, Object> metrics = new HashMap<>();
        metrics.put("queueDepth", (long) queueDepthGauge());
        metrics.put("runningCount", (long) runningCountGauge());
        metrics.put("failedRate", failedRateGauge());
        metrics.put("avgDurationSeconds", averageDurationGauge());
        return metrics;
    }

    /**
     * Startup recovery: converge non-terminal tasks to terminal state.
     * Strategy:
     * - pending/running + cancelRequested=true -> cancelled
     * - pending/running + cancelRequested=false -> failed
     */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void recoverNonTerminalTasksOnStartup() {
        List<Task> nonTerminalTasks = taskRepository.findByStatusIn(List.of("pending", "running"));
        if (nonTerminalTasks.isEmpty()) {
            return;
        }

        log.warn("Startup recovery: converging {} non-terminal task(s)", nonTerminalTasks.size());
        LocalDateTime now = LocalDateTime.now();

        for (Task task : nonTerminalTasks) {
            String previousStatus = task.getStatus();
            if (Boolean.TRUE.equals(task.getCancelRequested())) {
                task.setStatus("cancelled");
                task.setMessage("[cancelled] Task recovered on startup after cancel request");
                task.setError(null);
            } else {
                task.setStatus("failed");
                task.setMessage("[failed] Task recovered on startup from non-terminal state");
                task.setError("Task recovered on startup from stale status: " + previousStatus);
            }

            task.setCompletedAt(now);
            task.setProgress(100);
            taskRepository.save(task);
            removeFromQueue(task.getId());

            log.warn("Recovered task on startup: task_id={}, from_status={}, to_status={}",
                task.getId(), previousStatus, task.getStatus());
        }
    }
    
    /**
     * Add task to Redis queue
     */
    private void addToQueue(String taskId, long delayMillis) {
        try {
            long scheduleAt = System.currentTimeMillis() + Math.max(0L, delayMillis);
            redisTemplate.opsForZSet().add(TASK_QUEUE_KEY, taskId, scheduleAt);
        } catch (Exception e) {
            log.error("Failed to add task to queue: taskId={}", taskId, e);
        }
    }

    private int resolveMaxRetries(String taskType) {
        if ("document_parse".equals(taskType)) {
            return documentParseMaxRetries;
        }
        if ("knowledge_parse".equals(taskType)) {
            return knowledgeParseMaxRetries;
        }
        if ("knowledge_index".equals(taskType)) {
            return knowledgeIndexMaxRetries;
        }
        if ("knowledge_ingest".equals(taskType)) {
            return knowledgeIngestMaxRetries;
        }
        return defaultMaxRetries;
    }

    private long calculateBackoffSeconds(String taskType, int attempt) {
        int baseSeconds = defaultBackoffSeconds;
        if ("document_parse".equals(taskType)) {
            baseSeconds = documentParseBackoffSeconds;
        } else if ("knowledge_parse".equals(taskType)) {
            baseSeconds = knowledgeParseBackoffSeconds;
        } else if ("knowledge_index".equals(taskType)) {
            baseSeconds = knowledgeIndexBackoffSeconds;
        } else if ("knowledge_ingest".equals(taskType)) {
            baseSeconds = knowledgeIngestBackoffSeconds;
        }

        int exponent = Math.max(0, Math.min(attempt - 1, 6));
        long backoff = (long) baseSeconds * (1L << exponent);
        return Math.min(backoff, 300L);
    }

    private int resolveTimeoutSeconds(String taskType) {
        if ("document_parse".equals(taskType)) {
            return documentParseTimeoutSeconds;
        }
        if ("knowledge_parse".equals(taskType)) {
            return knowledgeParseTimeoutSeconds;
        }
        if ("knowledge_index".equals(taskType)) {
            return knowledgeIndexTimeoutSeconds;
        }
        if ("knowledge_ingest".equals(taskType)) {
            return knowledgeIngestTimeoutSeconds;
        }
        return defaultTimeoutSeconds;
    }

    private int resolveMinimumTimeoutSeconds() {
        int min = positiveOrDefault(defaultTimeoutSeconds, 3600);
        min = Math.min(min, positiveOrDefault(documentParseTimeoutSeconds, min));
        min = Math.min(min, positiveOrDefault(knowledgeParseTimeoutSeconds, min));
        min = Math.min(min, positiveOrDefault(knowledgeIndexTimeoutSeconds, min));
        min = Math.min(min, positiveOrDefault(knowledgeIngestTimeoutSeconds, min));
        return min;
    }

    private int positiveOrDefault(int value, int fallback) {
        return value > 0 ? value : fallback;
    }

    private LocalDateTime buildFromTime(Integer hours) {
        if (hours == null || hours <= 0) {
            return null;
        }
        return LocalDateTime.now().minusHours(hours);
    }

    private String extractFileIdFromParamMap(Map<String, String> params) {
        if (params == null || params.isEmpty()) {
            return null;
        }
        String fileId = params.get("fileId");
        if (fileId != null && !fileId.isBlank()) {
            return fileId;
        }
        String filePath = params.get("filePath");
        if (filePath != null && !filePath.isBlank()) {
            return filePath;
        }
        String fileIds = params.get("fileIds");
        if (fileIds == null || fileIds.isBlank()) {
            return null;
        }
        return fileIds.split(",")[0].trim();
    }

    private ReplayEligibility evaluateReplayEligibility(Task task) {
        if (!"failed".equals(task.getStatus()) && !"cancelled".equals(task.getStatus())) {
            return new ReplayEligibility(false, "invalid_status");
        }
        int maxRetries = task.getMaxRetries() != null ? task.getMaxRetries() : 3;
        int retryCount = task.getRetryCount() != null ? task.getRetryCount() : 0;
        if (retryCount >= maxRetries) {
            return new ReplayEligibility(false, "retries_exhausted");
        }
        return new ReplayEligibility(true, "eligible");
    }

    private void increaseReason(Map<String, Integer> reasonSummary, String reason) {
        Integer count = reasonSummary.get(reason);
        reasonSummary.put(reason, count == null ? 1 : count + 1);
    }

    private String classifyReplayFailureReason(Exception exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            return "unknown_error";
        }
        if (message.contains("maximum retries")) {
            return "retries_exhausted";
        }
        if (message.contains("Only failed or cancelled")) {
            return "invalid_status";
        }
        if (message.contains("TASK_NOT_FOUND")) {
            return "task_not_found";
        }
        return "retry_failed";
    }

    private double queueDepthGauge() {
        try {
            Long depth = redisTemplate.opsForZSet().zCard(TASK_QUEUE_KEY);
            return depth == null ? 0d : depth.doubleValue();
        } catch (Exception exception) {
            log.warn("Failed to read queue depth metric", exception);
            return 0d;
        }
    }

    private double runningCountGauge() {
        return taskRepository.countByStatus("running");
    }

    private double failedRateGauge() {
        long failedCount = taskRepository.countByStatus("failed");
        long completedCount = taskRepository.countByStatus("completed");
        long denominator = failedCount + completedCount;
        if (denominator == 0L) {
            return 0d;
        }
        return ((double) failedCount) / denominator;
    }

    private double averageDurationGauge() {
        Double avgSeconds = taskRepository.findAverageDurationSeconds();
        return avgSeconds == null ? 0d : avgSeconds;
    }
    
    /**
     * Remove task from Redis queue
     */
    private void removeFromQueue(String taskId) {
        try {
            redisTemplate.opsForZSet().remove(TASK_QUEUE_KEY, taskId);
        } catch (Exception e) {
            log.error("Failed to remove task from queue: taskId={}", taskId, e);
        }
    }
    
    /**
     * Publish progress to Redis pub/sub
     */
    private void publishProgress(String taskId, Integer progress, String message) {
        try {
            String key = TASK_PROGRESS_PREFIX + taskId;
            String value = String.format("{\"progress\":%d,\"message\":\"%s\",\"timestamp\":\"%s\"}", 
                progress, message != null ? message : "", LocalDateTime.now());
            
            redisTemplate.opsForValue().set(key, value, 5, TimeUnit.MINUTES);
            redisTemplate.convertAndSend("task:progress:" + taskId, value);
        } catch (Exception e) {
            log.error("Failed to publish progress: taskId={}", taskId, e);
        }
    }
    
    /**
     * Convert Task entity to DTO
     */
    private TaskStatusDto toDto(Task task) {
        return TaskStatusDto.builder()
            .taskId(task.getId())
            .taskType(task.getTaskType())
            .status(task.getStatus())
            .progress(task.getProgress())
            .message(task.getMessage())
            .result(task.getResult())
            .error(task.getError())
            .userId(task.getUserId())
            .priority(task.getPriority())
            .cancelRequested(Boolean.TRUE.equals(task.getCancelRequested()))
            .createdAt(task.getCreatedAt())
            .startedAt(task.getStartedAt())
            .completedAt(task.getCompletedAt())
            .build();
    }

    private TaskReplayAuditDto toReplayAuditDto(TaskReplayAudit audit) {
        return TaskReplayAuditDto.builder()
            .auditId(audit.getId())
            .taskTypeFilter(audit.getTaskTypeFilter())
            .hoursFilter(audit.getHoursFilter())
            .limitRequested(audit.getLimitRequested())
            .dryRun(Boolean.TRUE.equals(audit.getDryRun()))
            .selectedCount(audit.getSelectedCount())
            .eligibleCount(audit.getEligibleCount())
            .skippedCount(audit.getSkippedCount())
            .succeededCount(audit.getSucceededCount())
            .failedCount(audit.getFailedCount())
                .reasonSummary(audit.getReasonSummary() == null ? Map.of() : audit.getReasonSummary())
                .candidateTaskIds(audit.getCandidateTaskIds() == null ? List.of() : audit.getCandidateTaskIds())
                .replayedTaskIds(audit.getReplayedTaskIds() == null ? List.of() : audit.getReplayedTaskIds())
            .createdAt(audit.getCreatedAt())
            .build();
    }

    private record ReplayEligibility(boolean eligible, String reason) {
    }
}
