package com.yuxi.mcp.domain;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import io.r2dbc.postgresql.codec.Json;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * MCP Tool Execution Record
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("mcp_tool_executions")
public class MCPToolExecution {
    
    @Id
    private UUID executionId;
    
    private UUID toolId;
    private String sessionId;
    
    // Execution details
    private Json inputData;  // JSONB
    private Json outputData;  // JSONB
    
    // Status
    private String status;  // PENDING, RUNNING, COMPLETED, FAILED
    private String errorMessage;
    private String errorStackTrace;
    
    // Performance
    private Long executionTimeMs;
    private Integer retryCount;
    
    // Timestamps
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
}
