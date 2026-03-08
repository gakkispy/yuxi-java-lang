package com.yuxi.mcp.service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.mcp.domain.MCPContext;
import com.yuxi.mcp.repository.MCPContextRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Context Management Service
 * Manages conversation contexts and state
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ContextManagementService {
    
    private final MCPContextRepository contextRepository;
    private final ObjectMapper objectMapper;
    
    /**
     * Create new context
     */
    public Mono<MCPContext> createContext(String sessionId, String contextType, Map<String, Object> contextData) {
        MCPContext context = MCPContext.builder()
            .sessionId(sessionId)
            .contextType(contextType)
            .contextData(serializeJson(contextData))
            .sizeBytes((long) serializeJson(contextData).length())
            .messageCount(0)
            .isActive(true)
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now())
            .lastAccessedAt(LocalDateTime.now())
            .build();
        
        return contextRepository.save(context);
    }
    
    /**
     * Get context by ID
     */
    public Mono<MCPContext> getContext(UUID contextId) {
        return contextRepository.findById(contextId)
            .doOnNext(context -> updateLastAccessed(context.getContextId()).subscribe());
    }
    
    /**
     * Update context data
     */
    public Mono<MCPContext> updateContext(UUID contextId, Map<String, Object> updates) {
        return contextRepository.findById(contextId)
            .flatMap(context -> {
                Map<String, Object> currentData = deserializeJson(context.getContextData());
                currentData.putAll(updates);
                
                context.setContextData(serializeJson(currentData));
                context.setSizeBytes((long) context.getContextData().length());
                context.setUpdatedAt(LocalDateTime.now());
                context.setLastAccessedAt(LocalDateTime.now());
                
                return contextRepository.save(context);
            });
    }
    
    /**
     * Add message to context
     */
    public Mono<MCPContext> addMessage(UUID contextId, Map<String, Object> message) {
        return contextRepository.findById(contextId)
            .flatMap(context -> {
                Map<String, Object> contextData = deserializeJson(context.getContextData());
                
                @SuppressWarnings("unchecked")
                java.util.List<Object> messages = (java.util.List<Object>) contextData.computeIfAbsent("messages", k -> new java.util.ArrayList<>());
                messages.add(message);
                
                context.setContextData(serializeJson(contextData));
                context.setMessageCount((context.getMessageCount() != null ? context.getMessageCount() : 0) + 1);
                context.setSizeBytes((long) context.getContextData().length());
                context.setUpdatedAt(LocalDateTime.now());
                context.setLastAccessedAt(LocalDateTime.now());
                
                return contextRepository.save(context);
            });
    }
    
    /**
     * Get all contexts for session
     */
    public Flux<MCPContext> getSessionContexts(String sessionId) {
        return contextRepository.findBySessionId(sessionId);
    }
    
    /**
     * Delete context
     */
    public Mono<Void> deleteContext(UUID contextId) {
        return contextRepository.deleteById(contextId);
    }
    
    /**
     * Clear expired contexts
     */
    public Flux<MCPContext> clearExpiredContexts() {
        LocalDateTime now = LocalDateTime.now();
        return contextRepository.findByExpiresAtBefore(now)
            .flatMap(context -> contextRepository.delete(context).thenReturn(context));
    }
    
    /**
     * Update last accessed timestamp
     */
    private Mono<MCPContext> updateLastAccessed(UUID contextId) {
        return contextRepository.findById(contextId)
            .flatMap(context -> {
                context.setLastAccessedAt(LocalDateTime.now());
                return contextRepository.save(context);
            });
    }
    
    // Helper methods
    
    private String serializeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.error("Failed to serialize JSON", e);
            return "{}";
        }
    }
    
    private Map<String, Object> deserializeJson(String json) {
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            log.error("Failed to deserialize JSON", e);
            return new HashMap<>();
        }
    }
}
