package com.yuxi.mcp.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.mcp.protocol.MCPMessage;
import com.yuxi.mcp.service.MCPProtocolHandler;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;

/**
 * MCP Protocol Controller
 * Handles MCP protocol messages via HTTP
 */
@RestController
@RequestMapping("/api/v1/mcp")
@RequiredArgsConstructor
public class MCPController {
    
    private final MCPProtocolHandler protocolHandler;
    
    /**
     * Handle MCP message
     */
    @PostMapping("/message")
    public Mono<MCPMessage> handleMessage(@RequestBody MCPMessage message) {
        return protocolHandler.handleMessage(message);
    }
    
    /**
     * Get server info
     */
    @GetMapping("/info")
    public Mono<ServerInfo> getServerInfo() {
        ServerInfo info = new ServerInfo();
        info.setName("Yuxi-Know MCP Server");
        info.setVersion("1.0.0");
        info.setProtocolVersion("1.0.0");
        info.setCapabilities(new ServerCapabilities());
        return Mono.just(info);
    }
    
    // DTOs
    
    @lombok.Data
    public static class ServerInfo {
        private String name;
        private String version;
        private String protocolVersion;
        private ServerCapabilities capabilities;
    }
    
    @lombok.Data
    public static class ServerCapabilities {
        private boolean tools = true;
        private boolean resources = true;
        private boolean prompts = true;
        private boolean completion = false;
        private boolean streaming = false;
    }
}
