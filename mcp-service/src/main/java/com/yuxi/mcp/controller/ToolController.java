package com.yuxi.mcp.controller;

import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.mcp.domain.MCPTool;
import com.yuxi.mcp.domain.MCPToolExecution;
import com.yuxi.mcp.service.ToolExecutionService;
import com.yuxi.mcp.service.ToolManagementService;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Tool Controller
 * REST API for tool management and execution
 */
@RestController
@RequestMapping("/api/v1/mcp/tools")
@RequiredArgsConstructor
public class ToolController {
    
    private final ToolManagementService toolManagementService;
    private final ToolExecutionService toolExecutionService;
    
    /**
     * Register new tool
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<MCPTool> registerTool(@RequestBody MCPTool tool) {
        return toolManagementService.registerTool(tool);
    }
    
    /**
     * Get tool by ID
     */
    @GetMapping("/{id}")
    public Mono<MCPTool> getTool(@PathVariable UUID id) {
        return toolManagementService.getTool(id);
    }
    
    /**
     * List all tools
     */
    @GetMapping
    public Flux<MCPTool> listTools(
        @RequestParam(required = false) String category,
        @RequestParam(required = false) Boolean enabled
    ) {
        if (category != null) {
            return toolManagementService.listToolsByCategory(category);
        } else if (enabled != null && enabled) {
            return toolManagementService.listEnabledTools();
        }
        return toolManagementService.listAllTools();
    }
    
    /**
     * Update tool
     */
    @PutMapping("/{id}")
    public Mono<MCPTool> updateTool(
        @PathVariable UUID id,
        @RequestBody MCPTool updates
    ) {
        return toolManagementService.updateTool(id, updates);
    }
    
    /**
     * Enable/disable tool
     */
    @PatchMapping("/{id}/enabled")
    public Mono<MCPTool> setToolEnabled(
        @PathVariable UUID id,
        @RequestParam boolean enabled
    ) {
        return toolManagementService.setToolEnabled(id, enabled);
    }
    
    /**
     * Delete tool
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deleteTool(@PathVariable UUID id) {
        return toolManagementService.deleteTool(id);
    }
    
    /**
     * Execute tool
     */
    @PostMapping("/{toolName}/execute")
    public Mono<MCPToolExecution> executeTool(
        @PathVariable String toolName,
        @RequestBody ToolExecutionRequest request
    ) {
        return toolExecutionService.executeTool(toolName, request.getInput(), request.getSessionId());
    }
    
    /**
     * Get execution by ID
     */
    @GetMapping("/executions/{executionId}")
    public Mono<MCPToolExecution> getExecution(@PathVariable UUID executionId) {
        return toolExecutionService.getExecution(executionId);
    }
    
    /**
     * List executions for session
     */
    @GetMapping("/executions")
    public Flux<MCPToolExecution> listExecutions(@RequestParam String sessionId) {
        return toolExecutionService.listExecutions(sessionId);
    }
    
    /**
     * Get tool statistics
     */
    @GetMapping("/{id}/statistics")
    public Mono<Map<String, Object>> getStatistics(@PathVariable UUID id) {
        return toolManagementService.getToolStatistics(id);
    }
    
    // DTOs
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ToolExecutionRequest {
        private Map<String, Object> input;
        private String sessionId;
    }
}
