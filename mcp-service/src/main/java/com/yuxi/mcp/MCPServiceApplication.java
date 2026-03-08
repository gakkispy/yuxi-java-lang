package com.yuxi.mcp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.data.r2dbc.repository.config.EnableR2dbcRepositories;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * MCP Service Application
 * 
 * Model Context Protocol server for managing tools, contexts, and resources.
 * Provides:
 * - Tool registration and discovery
 * - Context management for conversations
 * - Resource provisioning and access
 * - MCP protocol message handling
 * - WebSocket and REST API support
 * 
 * @author Yuxi-Know Team
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableR2dbcRepositories
@EnableAsync
@EnableScheduling
public class MCPServiceApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(MCPServiceApplication.class, args);
    }
}
