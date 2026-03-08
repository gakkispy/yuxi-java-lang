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
 * MCP Resource
 * Represents files, data sources, APIs accessible via MCP
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("mcp_resources")
public class MCPResource {
    
    @Id
    private UUID resourceId;
    
    private String name;
    private String resourceType;  // FILE, DATABASE, API, MEMORY
    
    // Resource location
    private String uri;
    private String contentType;
    
    // Resource data
    private String resourceData;  // JSONB
    private String metadata;  // JSONB
    
    // Size and access
    private Long sizeBytes;
    private Long accessCount;
    
    // Permissions
    private Boolean isPublic;
    private String allowedUsers;
    private String allowedOperations;
    
    // Status
    private Boolean isAvailable;
    
    // Audit
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime lastAccessedAt;
}
