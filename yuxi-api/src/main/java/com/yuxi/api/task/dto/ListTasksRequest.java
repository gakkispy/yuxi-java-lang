package com.yuxi.api.task.dto;

import com.yuxi.api.common.PaginationRequest;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * List Tasks Request
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ListTasksRequest extends PaginationRequest {
    private static final long serialVersionUID = 1L;
    
    private String status;
    private Integer userId;
    private String taskType;
}
