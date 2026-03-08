package com.yuxi.api.task.dto;

import java.io.Serializable;
import java.util.List;

import com.yuxi.api.common.PaginationMeta;
import com.yuxi.api.common.Status;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * List Tasks Response
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ListTasksResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private List<TaskInfo> tasks;
    private PaginationMeta pagination;
}
