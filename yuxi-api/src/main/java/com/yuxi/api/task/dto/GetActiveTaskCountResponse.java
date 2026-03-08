package com.yuxi.api.task.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Get Active Task Count Response
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GetActiveTaskCountResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private Long count;
}
