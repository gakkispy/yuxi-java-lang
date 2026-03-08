package com.yuxi.taskservice.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Task Status DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskStatusDto {
    
    private String taskId;
    private String taskType;
    private String status;
    private Integer progress;
    private String message;
    private String result;
    private String error;
    private Integer userId;
    private Integer priority;
    private Boolean cancelRequested;
    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
}
