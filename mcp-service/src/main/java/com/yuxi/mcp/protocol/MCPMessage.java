package com.yuxi.mcp.protocol;

import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * MCP Protocol Message
 * Standard message format for Model Context Protocol
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MCPMessage {
    
    /**
     * Protocol version
     */
    private String version;
    
    /**
     * Message type: request, response, notification, error
     */
    private String type;
    
    /**
     * Method name for requests (e.g., "tools/list", "tools/call", "resources/read")
     */
    private String method;
    
    /**
     * Message ID for request/response correlation
     */
    private String id;
    
    /**
     * Parameters or payload
     */
    private Map<String, Object> params;
    
    /**
     * Result for responses
     */
    private Object result;
    
    /**
     * Error information
     */
    private MCPError error;
    
    /**
     * Metadata
     */
    private Map<String, Object> metadata;
}
