package com.yuxi.mcp.domain;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * MCP Tool Definition
 * Represents a tool that can be invoked by MCP clients
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("mcp_tools")
public class MCPTool {
    
    @Id
    private UUID toolId;
    
    private String name;
    private String description;
    private String version;
    
    // Tool definition (JSON Schema)
    private String inputSchema;
    private String outputSchema;
    
    // Metadata
    private String category;
    private String tags;
    private String provider;
    
    // Execution configuration
    private Boolean isAsync;
    private Integer timeoutSeconds;
    private Integer maxRetries;
    
    // Status
    private Boolean enabled;
    private Boolean verified;
    
    // Audit
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime lastUsedAt;
    private Long usageCount;
}
