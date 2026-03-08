package com.yuxi.common.constant;

/**
 * Common constants
 */
public class CommonConstants {
    
    // Role constants
    public static final String ROLE_SUPER_ADMIN = "super_admin";
    public static final String ROLE_ADMIN = "admin";
    public static final String ROLE_USER = "user";
    
    // Token constants
    public static final String TOKEN_PREFIX = "Bearer ";
    public static final String HEADER_AUTHORIZATION = "Authorization";
    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USERNAME = "X-Username";
    public static final String HEADER_ROLE = "X-User-Role";
    
    // Task status
    public static final String TASK_STATUS_PENDING = "pending";
    public static final String TASK_STATUS_RUNNING = "running";
    public static final String TASK_STATUS_COMPLETED = "completed";
    public static final String TASK_STATUS_FAILED = "failed";
    public static final String TASK_STATUS_CANCELLED = "cancelled";
    
    // File status
    public static final String FILE_STATUS_PENDING = "pending";
    public static final String FILE_STATUS_PROCESSING = "processing";
    public static final String FILE_STATUS_COMPLETED = "completed";
    public static final String FILE_STATUS_FAILED = "failed";
    
    // Knowledge base types
    public static final String KB_TYPE_DEFAULT = "default";
    public static final String KB_TYPE_LIGHTRAG = "lightrag";
    
    // Parser types
    public static final String PARSER_DEFAULT = "default";
    public static final String PARSER_PADDLEX = "paddlex";
    public static final String PARSER_MINERU = "mineru";
    
    private CommonConstants() {
        throw new IllegalStateException("Utility class");
    }
}
