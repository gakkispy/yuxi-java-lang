package com.yuxi.api.task;

import com.yuxi.api.task.dto.CancelTaskRequest;
import com.yuxi.api.task.dto.CancelTaskResponse;
import com.yuxi.api.task.dto.CreateTaskRequest;
import com.yuxi.api.task.dto.CreateTaskResponse;
import com.yuxi.api.task.dto.DeleteTaskRequest;
import com.yuxi.api.task.dto.DeleteTaskResponse;
import com.yuxi.api.task.dto.GetActiveTaskCountResponse;
import com.yuxi.api.task.dto.GetTaskRequest;
import com.yuxi.api.task.dto.GetTaskResponse;
import com.yuxi.api.task.dto.GetUserActiveTaskCountRequest;
import com.yuxi.api.task.dto.GetUserActiveTaskCountResponse;
import com.yuxi.api.task.dto.ListTasksRequest;
import com.yuxi.api.task.dto.ListTasksResponse;
import com.yuxi.api.task.dto.UpdateTaskStatusRequest;
import com.yuxi.api.task.dto.UpdateTaskStatusResponse;

/**
 * Task Service Interface for Dubbo
 */
public interface TaskService {
    
    /**
     * Create a new task
     */
    CreateTaskResponse createTask(CreateTaskRequest request);
    
    /**
     * Get task status by task ID
     */
    GetTaskResponse getTask(GetTaskRequest request);
    
    /**
     * List tasks with filters and pagination
     */
    ListTasksResponse listTasks(ListTasksRequest request);
    
    /**
     * Cancel a task
     */
    CancelTaskResponse cancelTask(CancelTaskRequest request);
    
    /**
     * Delete a task (only completed/failed/cancelled)
     */
    DeleteTaskResponse deleteTask(DeleteTaskRequest request);
    
    /**
     * Update task status (internal use)
     */
    UpdateTaskStatusResponse updateTaskStatus(UpdateTaskStatusRequest request);
    
    /**
     * Get active task count
     */
    GetActiveTaskCountResponse getActiveTaskCount();
    
    /**
     * Get user's active task count
     */
    GetUserActiveTaskCountResponse getUserActiveTaskCount(GetUserActiveTaskCountRequest request);
}
