package com.yuxi.api.task.dto;

import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Update Task Status Request
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTaskStatusRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String taskId;
    private String status;
    private Integer progress;
    private String message;
    private String result;
    private String error;
}
