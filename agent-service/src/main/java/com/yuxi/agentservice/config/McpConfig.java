package com.yuxi.agentservice.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import lombok.Data;

@Data
@Configuration
@ConfigurationProperties(prefix = "mcp")
public class McpConfig {

    private List<ServerConfig> servers = new ArrayList<>();
    private Integer timeout = 10;
    private Integer retryPolicy = 1;

    @Data
    public static class ServerConfig {
        private String name;
        private String url;
        private Boolean enabled = true;
    }
}
