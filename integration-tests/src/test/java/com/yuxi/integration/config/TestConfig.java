package com.yuxi.integration.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Integration Test Configuration
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "test")
public class TestConfig {
    
    private Timeout timeout = new Timeout();
    private Retry retry = new Retry();
    private Database database = new Database();
    private int concurrentUsers = 10;
    
    @Data
    public static class Timeout {
        private int seconds = 30;
    }
    
    @Data
    public static class Retry {
        private int attempts = 3;
    }
    
    @Data
    public static class Database {
        private String url;
        private String username;
        private String password;
    }
}
