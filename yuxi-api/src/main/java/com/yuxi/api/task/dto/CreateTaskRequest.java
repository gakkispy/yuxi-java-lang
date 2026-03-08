package com.yuxi.api.task.dto;

import java.io.Serializable;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Create Task Request
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTaskRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String taskType;
    private Map<String, String> params;
    private Integer userId;
    private Integer priority;
}
