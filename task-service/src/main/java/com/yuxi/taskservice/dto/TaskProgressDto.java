package com.yuxi.taskservice.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Task Progress DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskProgressDto {
    
    private String taskId;
    private Integer progress;
    private String message;
    private LocalDateTime timestamp;
}
