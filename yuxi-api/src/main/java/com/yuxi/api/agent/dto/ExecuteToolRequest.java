package com.yuxi.api.agent.dto;

import java.io.Serializable;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Execute Tool Request
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteToolRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String toolName;
    private Map<String, String> arguments;
    private String sessionId;
}
