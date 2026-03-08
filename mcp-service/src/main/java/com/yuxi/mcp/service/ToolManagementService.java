package com.yuxi.mcp.service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.yuxi.mcp.domain.MCPTool;
import com.yuxi.mcp.repository.MCPToolRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Tool Management Service
 * Handles tool registration, discovery, and lifecycle
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ToolManagementService {
    
    private final MCPToolRepository toolRepository;
    
    /**
     * Register a new tool
     */
    public Mono<MCPTool> registerTool(MCPTool tool) {
        tool.setCreatedAt(LocalDateTime.now());
        tool.setUpdatedAt(LocalDateTime.now());
        tool.setUsageCount(0L);
        
        if (tool.getEnabled() == null) {
            tool.setEnabled(true);
        }
        
        return toolRepository.save(tool);
    }
    
    /**
     * Get tool by ID
     */
    public Mono<MCPTool> getTool(UUID toolId) {
        return toolRepository.findById(toolId);
    }
    
    /**
     * Get tool by name
     */
    public Mono<MCPTool> getToolByName(String name) {
        return toolRepository.findByName(name);
    }
    
    /**
     * List all tools
     */
    public Flux<MCPTool> listAllTools() {
        return toolRepository.findAll();
    }
    
    /**
     * List enabled tools
     */
    public Flux<MCPTool> listEnabledTools() {
        return toolRepository.findByEnabled(true);
    }
    
    /**
     * List tools by category
     */
    public Flux<MCPTool> listToolsByCategory(String category) {
        return toolRepository.findByCategory(category);
    }
    
    /**
     * Update tool
     */
    public Mono<MCPTool> updateTool(UUID toolId, MCPTool updates) {
        return toolRepository.findById(toolId)
            .flatMap(existing -> {
                if (updates.getName() != null) existing.setName(updates.getName());
                if (updates.getDescription() != null) existing.setDescription(updates.getDescription());
                if (updates.getVersion() != null) existing.setVersion(updates.getVersion());
                if (updates.getInputSchema() != null) existing.setInputSchema(updates.getInputSchema());
                if (updates.getOutputSchema() != null) existing.setOutputSchema(updates.getOutputSchema());
                if (updates.getCategory() != null) existing.setCategory(updates.getCategory());
                if (updates.getEnabled() != null) existing.setEnabled(updates.getEnabled());
                
                existing.setUpdatedAt(LocalDateTime.now());
                
                return toolRepository.save(existing);
            });
    }
    
    /**
     * Enable/disable tool
     */
    public Mono<MCPTool> setToolEnabled(UUID toolId, boolean enabled) {
        return toolRepository.findById(toolId)
            .flatMap(tool -> {
                tool.setEnabled(enabled);
                tool.setUpdatedAt(LocalDateTime.now());
                return toolRepository.save(tool);
            });
    }
    
    /**
     * Delete tool
     */
    public Mono<Void> deleteTool(UUID toolId) {
        return toolRepository.deleteById(toolId);
    }
    
    /**
     * Get tool statistics
     */
    public Mono<Map<String, Object>> getToolStatistics(UUID toolId) {
        return toolRepository.findById(toolId)
            .map(tool -> {
                Map<String, Object> stats = new java.util.HashMap<>();
                stats.put("toolId", tool.getToolId());
                stats.put("name", tool.getName());
                stats.put("usageCount", tool.getUsageCount());
                stats.put("lastUsedAt", tool.getLastUsedAt());
                stats.put("enabled", tool.getEnabled());
                return stats;
            });
    }
}
