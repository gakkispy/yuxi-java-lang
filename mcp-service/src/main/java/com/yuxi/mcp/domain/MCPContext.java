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
 * MCP Context
 * Represents conversation context and state
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("mcp_contexts")
public class MCPContext {
    
    @Id
    private UUID contextId;
    
    private String sessionId;
    
    // Context data
    private String contextType;  // CONVERSATION, DOCUMENT, AGENT
    private String contextData;  // JSONB
    
    // Metadata
    private String metadata;  // JSONB
    private String tags;
    
    // Size tracking
    private Long sizeBytes;
    private Integer messageCount;
    
    // Status
    private Boolean isActive;
    
    // Timestamps
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime lastAccessedAt;
}
