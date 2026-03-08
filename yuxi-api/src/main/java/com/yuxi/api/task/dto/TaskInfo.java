package com.yuxi.api.task.dto;

import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Task Information
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    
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
    private String createdAt;
    private String startedAt;
    private String completedAt;
}
