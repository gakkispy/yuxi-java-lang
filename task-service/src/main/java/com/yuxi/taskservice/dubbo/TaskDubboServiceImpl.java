package com.yuxi.taskservice.dubbo;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.yuxi.api.common.PaginationMeta;
import com.yuxi.api.common.Status;
import com.yuxi.api.task.TaskService;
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
import com.yuxi.api.task.dto.TaskInfo;
import com.yuxi.api.task.dto.UpdateTaskStatusRequest;
import com.yuxi.api.task.dto.UpdateTaskStatusResponse;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.taskservice.dto.TaskStatusDto;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Task Dubbo Service Implementation
 */
@Slf4j
@DubboService(version = "1.0.0", group = "yuxi-know")
@RequiredArgsConstructor
public class TaskDubboServiceImpl implements TaskService {
    
    private final com.yuxi.taskservice.service.TaskService taskService;
    
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    
    @Override
    public CreateTaskResponse createTask(CreateTaskRequest request) {
        try {
            log.info("Creating task: type={}, userId={}", request.getTaskType(), request.getUserId());
            
            com.yuxi.taskservice.dto.CreateTaskRequest internalRequest = new com.yuxi.taskservice.dto.CreateTaskRequest();
            internalRequest.setTaskType(request.getTaskType());
            internalRequest.setParams(request.getParams() != null ? new HashMap<>(request.getParams()) : new HashMap<>());
            internalRequest.setUserId(request.getUserId());
            internalRequest.setPriority(request.getPriority() != null ? request.getPriority() : 5);
            
            TaskStatusDto result = taskService.createTask(internalRequest);
            
            CreateTaskResponse response = new CreateTaskResponse();
            response.setStatus(Status.success());
            response.setTask(toApiTaskInfo(result));
            
            log.info("Task created successfully: taskId={}", result.getTaskId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error creating task: {}", e.getMessage());
            CreateTaskResponse response = new CreateTaskResponse();
            response.setStatus(Status.error(e.getCode(),e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error creating task", e);
            CreateTaskResponse response = new CreateTaskResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to create task: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public GetTaskResponse getTask(GetTaskRequest request) {
        try {
            log.info("Getting task: taskId={}", request.getTaskId());
            
            TaskStatusDto task = taskService.getTask(request.getTaskId());
            
            GetTaskResponse response = new GetTaskResponse();
            response.setStatus(Status.success());
            response.setTask(toApiTaskInfo(task));
            
            log.info("Task retrieved successfully: taskId={}", request.getTaskId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error getting task: {}", e.getMessage());
            GetTaskResponse response = new GetTaskResponse();
            response.setStatus(Status.error(e.getCode(),e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error getting task", e);
            GetTaskResponse response = new GetTaskResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to get task: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public ListTasksResponse listTasks(ListTasksRequest request) {
        try {
            log.info("Listing tasks: status={}, userId={}, type={}", 
                request.getStatus(), request.getUserId(), request.getTaskType());
            
            int page = request.getPage() != null ? request.getPage() - 1 : 0;
            int pageSize = request.getPageSize() != null ? request.getPageSize() : 20;
            Pageable pageable = PageRequest.of(page, pageSize);
            
            com.yuxi.common.dto.PageRequest internalPageRequest = new com.yuxi.common.dto.PageRequest();
            internalPageRequest.setPage(request.getPage() != null ? request.getPage() : 1);
            internalPageRequest.setPageSize(pageSize);
            
            PageResponse<TaskStatusDto> pageResponse = taskService.listTasks(
                internalPageRequest,
                request.getStatus(),
                request.getUserId(),
                request.getTaskType()
            );
            
            List<TaskInfo> tasks = pageResponse.getItems().stream()
                .map(this::toApiTaskInfo)
                .toList();
            
            PaginationMeta pagination = new PaginationMeta();
            pagination.setTotal(pageResponse.getTotal());
            pagination.setPage(pageResponse.getPage());
            pagination.setPageSize(pageResponse.getPageSize());
            pagination.setTotalPages(pageResponse.getTotalPages());
            
            ListTasksResponse response = new ListTasksResponse();
            response.setStatus(Status.success());
            response.setTasks(tasks);
            response.setPagination(pagination);
            
            log.info("Listed {} tasks", tasks.size());
            return response;
            
        } catch (Exception e) {
            log.error("Error listing tasks", e);
            ListTasksResponse response = new ListTasksResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to list tasks: " + e.getMessage()));
            response.setTasks(new ArrayList<>());
            return response;
        }
    }
    
    @Override
    public CancelTaskResponse cancelTask(CancelTaskRequest request) {
        try {
            log.info("Cancelling task: taskId={}", request.getTaskId());
            
            taskService.cancelTask(request.getTaskId());
            
            CancelTaskResponse response = new CancelTaskResponse();
            response.setStatus(Status.success());
            
            log.info("Task cancelled successfully: taskId={}", request.getTaskId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error cancelling task: {}", e.getMessage());
            CancelTaskResponse response = new CancelTaskResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error cancelling task", e);
            CancelTaskResponse response = new CancelTaskResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to cancel task: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public DeleteTaskResponse deleteTask(DeleteTaskRequest request) {
        try {
            log.info("Deleting task: taskId={}", request.getTaskId());
            
            taskService.deleteTask(request.getTaskId());
            
            DeleteTaskResponse response = new DeleteTaskResponse();
            response.setStatus(Status.success());
            
            log.info("Task deleted successfully: taskId={}", request.getTaskId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error deleting task: {}", e.getMessage());
            DeleteTaskResponse response = new DeleteTaskResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error deleting task", e);
            DeleteTaskResponse response = new DeleteTaskResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to delete task: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public UpdateTaskStatusResponse updateTaskStatus(UpdateTaskStatusRequest request) {
        try {
            log.info("Updating task status: taskId={}, status={}", request.getTaskId(), request.getStatus());
            
            com.yuxi.taskservice.dto.UpdateTaskStatusRequest internalRequest = new com.yuxi.taskservice.dto.UpdateTaskStatusRequest();
            internalRequest.setStatus(request.getStatus());
            internalRequest.setProgress(request.getProgress());
            internalRequest.setMessage(request.getMessage());
            internalRequest.setResult(request.getResult());
            internalRequest.setError(request.getError());
            
            TaskStatusDto result = taskService.updateTaskStatus(request.getTaskId(), internalRequest);
            
            UpdateTaskStatusResponse response = new UpdateTaskStatusResponse();
            response.setStatus(Status.success());
            response.setTask(toApiTaskInfo(result));
            
            log.info("Task status updated successfully: taskId={}", request.getTaskId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error updating task status: {}", e.getMessage());
            UpdateTaskStatusResponse response = new UpdateTaskStatusResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error updating task status", e);
            UpdateTaskStatusResponse response = new UpdateTaskStatusResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to update task status: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public GetActiveTaskCountResponse getActiveTaskCount() {
        try {
            log.info("Getting active task count");
            
            long count = taskService.getActiveTaskCount();
            
            GetActiveTaskCountResponse response = new GetActiveTaskCountResponse();
            response.setStatus(Status.success());
            response.setCount(count);
            
            log.info("Active task count: {}", count);
            return response;
            
        } catch (Exception e) {
            log.error("Error getting active task count", e);
            GetActiveTaskCountResponse response = new GetActiveTaskCountResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to get active task count: " + e.getMessage()));
            response.setCount(0L);
            return response;
        }
    }
    
    @Override
    public GetUserActiveTaskCountResponse getUserActiveTaskCount(GetUserActiveTaskCountRequest request) {
        try {
            log.info("Getting user active task count: userId={}", request.getUserId());
            
            long count = taskService.getUserActiveTaskCount(request.getUserId());
            
            GetUserActiveTaskCountResponse response = new GetUserActiveTaskCountResponse();
            response.setStatus(Status.success());
            response.setCount(count);
            
            log.info("User active task count: userId={}, count={}", request.getUserId(), count);
            return response;
            
        } catch (Exception e) {
            log.error("Error getting user active task count", e);
            GetUserActiveTaskCountResponse response = new GetUserActiveTaskCountResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to get user active task count: " + e.getMessage()));
            response.setCount(0L);
            return response;
        }
    }
    
    /**
     * Convert internal TaskStatusDto to API TaskInfo
     */
    private TaskInfo toApiTaskInfo(TaskStatusDto dto) {
        TaskInfo info = new TaskInfo();
        info.setTaskId(dto.getTaskId());
        info.setTaskType(dto.getTaskType());
        info.setStatus(dto.getStatus());
        info.setProgress(dto.getProgress());
        info.setMessage(dto.getMessage());
        info.setResult(dto.getResult());
        info.setError(dto.getError());
        info.setUserId(dto.getUserId());
        info.setPriority(dto.getPriority());
        info.setCancelRequested(dto.getCancelRequested());
        info.setCreatedAt(dto.getCreatedAt() != null ? dto.getCreatedAt().format(FORMATTER) : "");
        info.setStartedAt(dto.getStartedAt() != null ? dto.getStartedAt().format(FORMATTER) : "");
        info.setCompletedAt(dto.getCompletedAt() != null ? dto.getCompletedAt().format(FORMATTER) : "");
        return info;
    }
}
