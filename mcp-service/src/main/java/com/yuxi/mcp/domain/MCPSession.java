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
 * MCP Session
 * Tracks client connections and activity
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("mcp_sessions")
public class MCPSession {
    
    @Id
    private UUID sessionId;
    
    private String clientId;
    
    // Session info
    private String sessionName;
    private String capabilities;  // JSONB
    
    // Connection
    private String connectionType;  // WEBSOCKET, HTTP, GRPC
    private String clientInfo;  // JSONB
    
    // Status
    private Boolean isActive;
    
    // Statistics
    private Long messageCount;
    private Long toolCallCount;
    private Long errorCount;
    
    // Timestamps
    private LocalDateTime createdAt;
    private LocalDateTime lastActivityAt;
    private LocalDateTime closedAt;
}
