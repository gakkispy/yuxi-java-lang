package com.yuxi.api.task.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Create Task Response
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTaskResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private TaskInfo task;
}
