package com.yuxi.common.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Standard error codes
 */
@Getter
@AllArgsConstructor
public enum ErrorCode {
    // Success
    SUCCESS(200, "Success"),

    // Client errors (400-499)
    BAD_REQUEST(400, "Bad request"),
    UNAUTHORIZED(401, "Unauthorized"),
    FORBIDDEN(403, "Forbidden"),
    NOT_FOUND(404, "Resource not found"),
    CONFLICT(409, "Resource conflict"),
    INVALID_PARAMS(422, "Invalid parameters"),
    VALIDATION_ERROR(422, "Validation error"),

    // Server errors (500-599)
    SYSTEM_ERROR(500, "System error"),
    INTERNAL_ERROR(500, "Internal server error"),
    SERVICE_UNAVAILABLE(503, "Service unavailable"),

    // Business errors (1000+)
    USER_NOT_FOUND(1001, "User not found"),
    USER_ALREADY_EXISTS(1002, "User already exists"),
    INVALID_CREDENTIALS(1003, "Invalid username or password"),
    TOKEN_EXPIRED(1004, "Token expired"),
    TOKEN_INVALID(1005, "Invalid token"),
    
    KNOWLEDGE_BASE_NOT_FOUND(2001, "Knowledge base not found"),
    FILE_NOT_FOUND(2002, "File not found"),
    FILE_UPLOAD_FAILED(2003, "File upload failed"),
    FILE_PROCESSING_FAILED(2004, "File processing failed"),
    
    GRAPH_NOT_FOUND(3001, "Graph not found"),
    NODE_NOT_FOUND(3002, "Node not found"),
    EDGE_NOT_FOUND(3003, "Edge not found"),
    
    TASK_NOT_FOUND(4001, "Task not found"),
    TASK_ALREADY_RUNNING(4002, "Task already running"),
    TASK_CANCEL_FAILED(4003, "Failed to cancel task"),
    
    SESSION_NOT_FOUND(5001, "Session not found"),
    MESSAGE_NOT_FOUND(5002, "Message not found"),
    
    DEPARTMENT_NOT_FOUND(6001, "Department not found"),
    DEPARTMENT_HAS_USERS(6002, "Department has users, cannot delete"),

    CONFIG_NOT_FOUND(7001, "Configuration not found"),
    FAILED_TO_GET_CONFIG(7002, "Failed to get configuration"),
    FAILED_TO_UPDATE_CONFIG(7003, "Failed to update configuration");

    private final int code;
    private final String message;
}
