package com.yuxi.api.agent.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Execute Agent Sync Response
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteAgentSyncResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private String message;
}
