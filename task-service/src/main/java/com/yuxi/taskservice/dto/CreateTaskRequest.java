package com.yuxi.taskservice.dto;

import java.util.Map;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Create Task Request DTO
 */
@Data
public class CreateTaskRequest {
    
    @NotBlank(message = "Task type is required")
    private String taskType;
    
    private Map<String, String> params;
    
    @NotNull(message = "User ID is required")
    private Integer userId;
    
    @Min(value = 0, message = "Priority must be between 0 and 10")
    @Max(value = 10, message = "Priority must be between 0 and 10")
    private Integer priority = 5; // Default priority
}
