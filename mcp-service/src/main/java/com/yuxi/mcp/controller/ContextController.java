package com.yuxi.mcp.controller;

import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.mcp.domain.MCPContext;
import com.yuxi.mcp.service.ContextManagementService;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Context Controller
 * REST API for context management
 */
@RestController
@RequestMapping("/api/v1/mcp/contexts")
@RequiredArgsConstructor
public class ContextController {
    
    private final ContextManagementService contextManagementService;
    
    /**
     * Create new context
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<MCPContext> createContext(@RequestBody CreateContextRequest request) {
        return contextManagementService.createContext(
            request.getSessionId(),
            request.getContextType(),
            request.getContextData()
        );
    }
    
    /**
     * Get context by ID
     */
    @GetMapping("/{id}")
    public Mono<MCPContext> getContext(@PathVariable UUID id) {
        return contextManagementService.getContext(id);
    }
    
    /**
     * Update context
     */
    @PutMapping("/{id}")
    public Mono<MCPContext> updateContext(
        @PathVariable UUID id,
        @RequestBody Map<String, Object> updates
    ) {
        return contextManagementService.updateContext(id, updates);
    }
    
    /**
     * Add message to context
     */
    @PostMapping("/{id}/messages")
    public Mono<MCPContext> addMessage(
        @PathVariable UUID id,
        @RequestBody Map<String, Object> message
    ) {
        return contextManagementService.addMessage(id, message);
    }
    
    /**
     * Get session contexts
     */
    @GetMapping
    public Flux<MCPContext> getSessionContexts(@RequestParam String sessionId) {
        return contextManagementService.getSessionContexts(sessionId);
    }
    
    /**
     * Delete context
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deleteContext(@PathVariable UUID id) {
        return contextManagementService.deleteContext(id);
    }
    
    /**
     * Clear expired contexts
     */
    @PostMapping("/clear-expired")
    public Flux<MCPContext> clearExpiredContexts() {
        return contextManagementService.clearExpiredContexts();
    }
    
    // DTOs
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateContextRequest {
        private String sessionId;
        private String contextType;
        private Map<String, Object> contextData;
    }
}
