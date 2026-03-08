package com.yuxi.agentservice.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.agentservice.service.AgentOrchestratorService;
import com.yuxi.agentservice.state.ChatbotState;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

/**
 * Agent REST Controller
 * 
 * Provides HTTP API for agent operations
 */
@Slf4j
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentController {
    
    private final AgentOrchestratorService orchestratorService;
    
    /**
     * Execute chat (non-streaming)
     */
    @PostMapping("/chat")
    public ResponseEntity<Map<String, Object>> chat(@RequestBody ChatRequest request) {
        log.info("HTTP chat request - sessionId: {}", request.getSessionId());
        
        try {
            String sessionId = request.getSessionId() != null ? 
                request.getSessionId() : UUID.randomUUID().toString();
            
            ChatbotState state = orchestratorService.executeChat(
                sessionId,
                request.getUserId(),
                request.getMessage(),
                request.getKnowledgeBaseIds()
            );
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("sessionId", sessionId);
            response.put("messages", state.getMessages());
            response.put("completed", state.getCompleted());
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error in chat", e);
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("error", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }
    
    /**
     * Execute chat with streaming (SSE)
     * 
     * Phase 2 Step 7.2: Streaming endpoint for real-time UI updates
     * 
     * @see docs/vibe/phase2-step7-langgraph4j-implementation.md#2.3-流式响应实现
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Map<String, Object>>> chatStream(@RequestBody ChatRequest request) {
        log.info("HTTP chatStream request - sessionId: {}", request.getSessionId());
        
        try {
            String sessionId = request.getSessionId() != null ? 
                request.getSessionId() : UUID.randomUUID().toString();
            
            return orchestratorService.executeStreamingChat(
                sessionId,
                request.getUserId(),
                request.getMessage(),
                request.getKnowledgeBaseIds()
            );
            
        } catch (Exception e) {
            log.error("Error in chatStream", e);
            // Return error as single SSE event
            return Flux.just(ServerSentEvent.<Map<String, Object>>builder()
                .event("message")
                .data(Map.of(
                    "status", "error",
                    "error_type", "initialization_error",
                    "error_message", e.getMessage()
                ))
                .build());
        }
    }
    
    /**
     * Get conversation history
     */
    @GetMapping("/history/{sessionId}")
    public ResponseEntity<Map<String, Object>> getHistory(@PathVariable String sessionId) {
        log.info("HTTP getHistory request - sessionId: {}", sessionId);
        
        try {
            ChatbotState state = orchestratorService.getHistory(sessionId);
            
            Map<String, Object> response = new HashMap<>();
            if (state != null) {
                response.put("success", true);
                response.put("sessionId", sessionId);
                response.put("messages", state.getMessages());
                response.put("completed", state.getCompleted());
            } else {
                response.put("success", false);
                response.put("error", "Session not found");
            }
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error in getHistory", e);
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("error", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }
    
    /**
     * Clear conversation history
     */
    @DeleteMapping("/history/{sessionId}")
    public ResponseEntity<Map<String, Object>> clearHistory(@PathVariable String sessionId) {
        log.info("HTTP clearHistory request - sessionId: {}", sessionId);
        
        try {
            orchestratorService.clearHistory(sessionId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "History cleared");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error in clearHistory", e);
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("error", e.getMessage());
            return ResponseEntity.status(500).body(error);
        }
    }
    
    /**
     * Health check
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "UP");
        response.put("service", "agent-service");
        return ResponseEntity.ok(response);
    }
    
    // Request DTOs
    
    public static class ChatRequest {
        private String sessionId;
        private Long userId;
        private String message;
        private List<String> knowledgeBaseIds;
        
        public String getSessionId() { return sessionId; }
        public void setSessionId(String sessionId) { this.sessionId = sessionId; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        public List<String> getKnowledgeBaseIds() { return knowledgeBaseIds; }
        public void setKnowledgeBaseIds(List<String> knowledgeBaseIds) { 
            this.knowledgeBaseIds = knowledgeBaseIds; 
        }
    }
}
