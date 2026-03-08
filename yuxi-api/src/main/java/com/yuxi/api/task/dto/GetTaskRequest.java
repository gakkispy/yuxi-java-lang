package com.yuxi.api.task.dto;

import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Get Task Request
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GetTaskRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String taskId;
}
