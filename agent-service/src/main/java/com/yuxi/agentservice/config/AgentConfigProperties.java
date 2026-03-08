package com.yuxi.agentservice.config;

import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import lombok.Data;

/**
 * Agent Configuration Properties
 * 
 * Binds configuration from application.yml
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "agent")
public class AgentConfigProperties {
    
    private LlmConfig llm = new LlmConfig();
    private RagConfig rag = new RagConfig();
    private McpConfig mcp = new McpConfig();
    private ToolsConfig tools = new ToolsConfig();
    
    @Data
    public static class LlmConfig {
        private String defaultProvider = "openai";
        private String defaultModel = "gpt-4o-mini";
        private int timeout = 30000;
        private int maxRetries = 3;
    }
    
    @Data
    public static class RagConfig {
        private boolean enabled = true;
        private int topK = 5;
        private double similarityThreshold = 0.7;
    }
    
    @Data
    public static class McpConfig {
        private boolean enabled = false;
        private String baseUrl = "http://localhost:8091";
        private int timeoutSeconds = 10;
    }
    
    @Data
    public static class ToolsConfig {
        private Map<String, Boolean> knowledge = new HashMap<>();
        private Map<String, Boolean> webSearch = new HashMap<>();
        private Map<String, Boolean> calculator = new HashMap<>();
        private Map<String, Boolean> database = new HashMap<>();
        private Map<String, Boolean> humanInterrupt = new HashMap<>();
        
        public boolean isKnowledgeEnabled() {
            return knowledge.getOrDefault("enabled", true);
        }
        
        public boolean isWebSearchEnabled() {
            return webSearch.getOrDefault("enabled", true);
        }
        
        public boolean isCalculatorEnabled() {
            return calculator.getOrDefault("enabled", true);
        }
        
        public boolean isDatabaseEnabled() {
            return database.getOrDefault("enabled", true);
        }

        public boolean isHumanInterruptEnabled() {
            return humanInterrupt.getOrDefault("enabled", true);
        }
    }
}
