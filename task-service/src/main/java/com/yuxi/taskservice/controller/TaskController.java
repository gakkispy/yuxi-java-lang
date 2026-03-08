package com.yuxi.taskservice.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.dto.Result;
import com.yuxi.taskservice.dto.CreateTaskRequest;
import com.yuxi.taskservice.dto.TaskReplayAuditDto;
import com.yuxi.taskservice.dto.TaskStatusDto;
import com.yuxi.taskservice.dto.UpdateTaskStatusRequest;
import com.yuxi.taskservice.service.TaskService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Task REST Controller
 */
@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {
    
    private final TaskService taskService;
    
    /**
     * Create task
     */
    @PostMapping
    public Result<TaskStatusDto> createTask(@Valid @RequestBody CreateTaskRequest request) {
        TaskStatusDto task = taskService.createTask(request);
        return Result.success(task);
    }
    
    /**
     * Get task status
     */
    @GetMapping("/{taskId}")
    public Result<TaskStatusDto> getTask(@PathVariable String taskId) {
        TaskStatusDto task = taskService.getTask(taskId);
        return Result.success(task);
    }
    
    /**
     * List tasks
     */
    @GetMapping
    public Result<PageResponse<TaskStatusDto>> listTasks(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer userId,
            @RequestParam(required = false) String taskType) {
        
        PageRequest pageRequest = PageRequest.builder()
            .page(page)
            .pageSize(pageSize)
            .sortBy("createdAt")
            .order("desc")
            .build();
        PageResponse<TaskStatusDto> response = taskService.listTasks(
            pageRequest, status, userId, taskType);
        return Result.success(response);
    }
    
    /**
     * Cancel task
     */
    @PostMapping("/{taskId}/cancel")
    public Result<Boolean> cancelTask(@PathVariable String taskId) {
        boolean cancelled = taskService.cancelTask(taskId);
        return Result.success(cancelled);
    }
    
    /**
     * Delete task
     */
    @DeleteMapping("/{taskId}")
    public Result<Void> deleteTask(@PathVariable String taskId) {
        taskService.deleteTask(taskId);
        return Result.success();
    }
    
    /**
     * Update task status (internal API)
     */
    @PutMapping("/{taskId}/status")
    public Result<TaskStatusDto> updateTaskStatus(
            @PathVariable String taskId,
            @Valid @RequestBody UpdateTaskStatusRequest request) {
        TaskStatusDto task = taskService.updateTaskStatus(taskId, request);
        return Result.success(task);
    }
    
    /**
     * Retry a failed task
     */
    @PostMapping("/{taskId}/retry")
    public Result<Boolean> retryTask(@PathVariable String taskId) {
        boolean retried = taskService.retryTask(taskId);
        return Result.success(retried);
    }

    /**
     * Get active task count
     */
    @GetMapping("/stats/active")
    public Result<Long> getActiveTaskCount() {
        long count = taskService.getActiveTaskCount();
        return Result.success(count);
    }

    /**
     * Get operational task metrics
     */
    @GetMapping("/stats/metrics")
    public Result<Map<String, Object>> getTaskMetrics() {
        return Result.success(taskService.getOperationalMetrics());
    }

    /**
     * List failed tasks for operation and replay targeting
     */
    @GetMapping("/admin/failed")
    public Result<PageResponse<TaskStatusDto>> listFailedTasks(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) String taskType,
            @RequestParam(required = false) Integer hours) {

        PageRequest pageRequest = PageRequest.builder()
            .page(page)
            .pageSize(pageSize)
            .sortBy("createdAt")
            .order("desc")
            .build();

        return Result.success(taskService.listFailedTasks(pageRequest, taskType, hours));
    }

    /**
     * Replay failed tasks by filter
     */
    @PostMapping("/admin/replay-failed")
    public Result<Map<String, Object>> replayFailedTasks(
            @RequestParam(required = false) String taskType,
            @RequestParam(required = false) Integer hours,
            @RequestParam(defaultValue = "20") Integer limit,
            @RequestParam(defaultValue = "false") Boolean dryRun) {
        return Result.success(taskService.replayFailedTasks(taskType, hours, limit, dryRun));
    }

    /**
     * List replay audit records
     */
    @GetMapping("/admin/replay-audits")
    public Result<PageResponse<TaskReplayAuditDto>> listReplayAudits(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) String taskType,
            @RequestParam(required = false) Integer hours,
            @RequestParam(required = false) Boolean dryRun) {

        PageRequest pageRequest = PageRequest.builder()
            .page(page)
            .pageSize(pageSize)
            .sortBy("createdAt")
            .order("desc")
            .build();

        return Result.success(taskService.listReplayAudits(pageRequest, taskType, hours, dryRun));
    }
}
