package com.yuxi.api.agent.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Execute Tool Response
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteToolResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private String result;
    private Boolean success;
    private String error;
}
