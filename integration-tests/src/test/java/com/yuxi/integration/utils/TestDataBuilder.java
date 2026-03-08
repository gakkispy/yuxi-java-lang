package com.yuxi.integration.utils;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Utility class for building test data
 */
public class TestDataBuilder {
    
    /**
     * Build a test agent execution request
     */
    public static Map<String, Object> buildAgentRequest(String message, String agentId) {
        return buildAgentRequest(message, agentId, null);
    }
    
    /**
     * Build a test agent execution request with session
     */
    public static Map<String, Object> buildAgentRequest(String message, String agentId, String sessionId) {
        Map<String, Object> request = new HashMap<>();
        request.put("message", message);
        request.put("agentId", agentId != null ? agentId : "simple-chat");
        request.put("sessionId", sessionId != null ? sessionId : generateSessionId());
        return request;
    }
    
    /**
     * Build a test case for evaluation
     */
    public static Map<String, Object> buildTestCase(String name, String input, String expected) {
        return buildTestCase(name, input, expected, null, null);
    }
    
    /**
     * Build a comprehensive test case
     */
    public static Map<String, Object> buildTestCase(String name, String input, String expected, 
                                                     String agentId, String category) {
        Map<String, Object> testCase = new HashMap<>();
        testCase.put("name", name != null ? name : "Test Case " + UUID.randomUUID());
        testCase.put("description", "Auto-generated test case");
        testCase.put("inputText", input != null ? input : "Test input");
        testCase.put("expectedOutput", expected != null ? expected : "Test output");
        testCase.put("agentId", agentId != null ? agentId : "simple-chat");
        testCase.put("category", category != null ? category : "general");
        testCase.put("difficulty", "MEDIUM");
        testCase.put("createdBy", "test-automation");
        return testCase;
    }
    
    /**
     * Build an MCP tool registration request
     */
    public static Map<String, Object> buildMCPTool(String name, String description) {
        return buildMCPTool(name, description, null, null);
    }
    
    /**
     * Build a comprehensive MCP tool
     */
    public static Map<String, Object> buildMCPTool(String name, String description, 
                                                    String inputSchema, String category) {
        Map<String, Object> tool = new HashMap<>();
        tool.put("name", name != null ? name : "test_tool_" + UUID.randomUUID());
        tool.put("description", description != null ? description : "Test tool description");
        tool.put("version", "1.0.0");
        
        if (inputSchema != null) {
            tool.put("inputSchema", inputSchema);
        } else {
            tool.put("inputSchema", "{\"type\":\"object\",\"properties\":{\"input\":{\"type\":\"string\"}}}");
        }
        
        tool.put("category", category != null ? category : "utility");
        tool.put("provider", "test-provider");
        tool.put("timeoutSeconds", 30);
        tool.put("enabled", true);
        
        return tool;
    }
    
    /**
     * Build an MCP context request
     */
    public static Map<String, Object> buildMCPContext(String sessionId, String contextType) {
        Map<String, Object> context = new HashMap<>();
        context.put("sessionId", sessionId != null ? sessionId : generateSessionId());
        context.put("contextType", contextType != null ? contextType : "CONVERSATION");
        
        Map<String, Object> contextData = new HashMap<>();
        contextData.put("userId", "test-user");
        contextData.put("timestamp", System.currentTimeMillis());
        context.put("contextData", contextData);
        
        return context;
    }
    
    /**
     * Build an MCP resource request
     */
    public static Map<String, Object> buildMCPResource(String name, String resourceType, String uri) {
        Map<String, Object> resource = new HashMap<>();
        resource.put("name", name != null ? name : "test_resource_" + UUID.randomUUID());
        resource.put("resourceType", resourceType != null ? resourceType : "FILE");
        resource.put("uri", uri != null ? uri : "file:///test/resource.txt");
        resource.put("contentType", "text/plain");
        resource.put("isPublic", false);
        resource.put("createdBy", "test-automation");
        
        return resource;
    }
    
    /**
     * Build an MCP protocol message
     */
    public static Map<String, Object> buildMCPMessage(String method, Map<String, Object> params) {
        Map<String, Object> message = new HashMap<>();
        message.put("version", "1.0.0");
        message.put("type", "request");
        message.put("method", method);
        message.put("id", UUID.randomUUID().toString());
        message.put("params", params != null ? params : new HashMap<>());
        
        return message;
    }
    
    /**
     * Generate a unique session ID
     */
    public static String generateSessionId() {
        return "test-session-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
    
    /**
     * Generate a unique user ID
     */
    public static String generateUserId() {
        return "test-user-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
