package com.yuxi.agentservice.config;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import lombok.Data;

/**
 * LLM Configuration
 * 
 * Reads multi-provider LLM configuration from application.yml
 * Supports: OpenAI, SiliconFlow, DeepSeek
 * 
 * Reference: Python implementation src/agents/common/models.py
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "llm")
public class LLMConfig {
    
    /**
     * Default LLM provider (openai, siliconflow, deepseek)
     */
    private String defaultProvider = "openai";
    
    /**
     * Provider-specific configurations
     */
    private Map<String, ProviderConfig> providers = new HashMap<>();
    
    /**
     * OpenAI configuration
     */
    private ProviderConfig openai = new ProviderConfig();
    
    /**
     * SiliconFlow configuration
     */
    private ProviderConfig siliconflow = new ProviderConfig();
    
    /**
     * DeepSeek configuration
     */
    private ProviderConfig deepseek = new ProviderConfig();
    
    /**
     * Embedding configuration
     */
    private EmbeddingConfig embedding = new EmbeddingConfig();
    
    /**
     * Get effective provider configuration
     */
    public ProviderConfig getProviderConfig(String provider) {
        if (provider == null || provider.isEmpty()) {
            provider = defaultProvider;
        }
        
        switch (provider.toLowerCase()) {
            case "openai":
                return openai;
            case "siliconflow":
                return siliconflow;
            case "deepseek":
                return deepseek;
            default:
                throw new IllegalArgumentException("Unknown LLM provider: " + provider);
        }
    }
    
    /**
     * Provider-specific configuration
     */
    @Data
    public static class ProviderConfig {
        private String apiKey = "";
        private String baseUrl = "https://api.openai.com/";
        private String model = "gpt-4o-mini";
        private Integer timeout = 300; // seconds
        private Double temperature = 0.7;
        private Integer maxTokens = 4096;
        private Integer maxRetries = 3;
        private Long retryDelay = 1000L; // milliseconds
        
        /**
         * Get timeout as Duration
         */
        public Duration getTimeoutDuration() {
            return Duration.ofSeconds(timeout != null ? timeout : 300);
        }
    }
    
    /**
     * Embedding configuration
     */
    @Data
    public static class EmbeddingConfig {
        private String provider = "openai";
        private String apiKey = "";
        private String baseUrl = "https://api.openai.com/";
        private String model = "text-embedding-3-small";
        private Integer dimension = 1536;
        private Integer timeout = 60; // seconds
    }
}