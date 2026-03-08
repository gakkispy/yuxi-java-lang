package com.yuxi.taskservice.dto;

import lombok.Data;

/**
 * Update Task Status Request DTO
 */
@Data
public class UpdateTaskStatusRequest {
    
    private String status;
    private Integer progress;
    private String message;
    private String result;
    private String error;
}
