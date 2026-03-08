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
 * MCP Prompt Template
 * Reusable prompt templates with variables
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("mcp_prompts")
public class MCPPrompt {
    
    @Id
    private UUID promptId;
    
    private String name;
    private String description;
    
    // Prompt content
    private String template;
    private String variables;  // JSONB array
    
    // Metadata
    private String category;
    private String tags;
    private String useCase;
    
    // Validation
    private String inputSchema;  // JSONB
    private String outputFormat;  // text, json, markdown
    
    // Usage
    private Boolean isActive;
    private Long usageCount;
    
    // Audit
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime lastUsedAt;
}
