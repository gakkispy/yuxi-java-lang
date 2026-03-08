package com.yuxi.mcp.protocol;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * MCP Error
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MCPError {
    
    private Integer code;
    private String message;
    private Object data;
    
    // Standard error codes
    public static final int PARSE_ERROR = -32700;
    public static final int INVALID_REQUEST = -32600;
    public static final int METHOD_NOT_FOUND = -32601;
    public static final int INVALID_PARAMS = -32602;
    public static final int INTERNAL_ERROR = -32603;
    public static final int TOOL_NOT_FOUND = -32001;
    public static final int TOOL_EXECUTION_ERROR = -32002;
    public static final int RESOURCE_NOT_FOUND = -32003;
    public static final int CONTEXT_NOT_FOUND = -32004;
    public static final int AUTHENTICATION_ERROR = -32005;
    public static final int AUTHORIZATION_ERROR = -32006;
}
