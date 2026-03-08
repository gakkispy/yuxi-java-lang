package com.yuxi.mcp.service;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.yuxi.mcp.domain.MCPPrompt;
import com.yuxi.mcp.domain.MCPResource;
import com.yuxi.mcp.protocol.MCPError;
import com.yuxi.mcp.protocol.MCPMessage;
import com.yuxi.mcp.repository.MCPPromptRepository;
import com.yuxi.mcp.repository.MCPResourceRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * MCP Protocol Handler
 * Handles MCP protocol messages and routing
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MCPProtocolHandler {
    
    private final ToolExecutionService toolExecutionService;
    private final ToolManagementService toolManagementService;
    private final ContextManagementService contextManagementService;
    private final MCPResourceRepository resourceRepository;
    private final MCPPromptRepository promptRepository;
    
    /**
     * Handle incoming MCP message
     */
    public Mono<MCPMessage> handleMessage(MCPMessage request) {
        log.info("Handling MCP message: {} - {}", request.getType(), request.getMethod());
        
        // Validate message
        if (request.getMethod() == null || request.getMethod().isEmpty()) {
            return Mono.just(createErrorResponse(request.getId(), 
                MCPError.INVALID_REQUEST, "Method is required"));
        }
        
        // Route to appropriate handler
        return switch (request.getMethod()) {
            case "tools/list" -> handleToolsList(request);
            case "tools/call" -> handleToolCall(request);
            case "resources/list" -> handleResourcesList(request);
            case "resources/read" -> handleResourceRead(request);
            case "prompts/list" -> handlePromptsList(request);
            case "prompts/get" -> handlePromptGet(request);
            case "completion/complete" -> handleCompletion(request);
            default -> Mono.just(createErrorResponse(request.getId(), 
                MCPError.METHOD_NOT_FOUND, "Method not found: " + request.getMethod()));
        };
    }
    
    /**
     * Handle tools/list
     */
    private Mono<MCPMessage> handleToolsList(MCPMessage request) {
        return toolManagementService.listEnabledTools()
            .collectList()
            .map(tools -> {
                Map<String, Object> result = new HashMap<>();
                result.put("tools", tools);
                return createSuccessResponse(request.getId(), result);
            });
    }
    
    /**
     * Handle tools/call
     */
    private Mono<MCPMessage> handleToolCall(MCPMessage request) {
        String toolName = (String) request.getParams().get("name");
        @SuppressWarnings("unchecked")
        Map<String, Object> arguments = (Map<String, Object>) request.getParams().get("arguments");
        String sessionId = (String) request.getParams().get("sessionId");
        
        if (toolName == null) {
            return Mono.just(createErrorResponse(request.getId(), 
                MCPError.INVALID_PARAMS, "Tool name is required"));
        }
        
        return toolExecutionService.executeTool(toolName, arguments, sessionId)
            .map(execution -> {
                Map<String, Object> result = new HashMap<>();
                result.put("executionId", execution.getExecutionId());
                result.put("status", execution.getStatus());
                result.put("output", execution.getOutputData() != null ? execution.getOutputData().asString() : null);
                return createSuccessResponse(request.getId(), result);
            })
            .onErrorResume(error -> Mono.just(createErrorResponse(request.getId(), 
                MCPError.TOOL_EXECUTION_ERROR, error.getMessage())));
    }
    
    /**
     * Handle resources/list
     */
    private Mono<MCPMessage> handleResourcesList(MCPMessage request) {
        return resourceRepository.findByIsAvailable(true)
            .map(this::toResourceSummary)
            .collectList()
            .map(resources -> {
                Map<String, Object> result = new HashMap<>();
                result.put("resources", resources);
                return createSuccessResponse(request.getId(), result);
            });
    }
    
    /**
     * Handle resources/read
     */
    private Mono<MCPMessage> handleResourceRead(MCPMessage request) {
        Map<String, Object> params = request.getParams() != null ? request.getParams() : Map.of();
        String resourceId = asString(params.get("resourceId"));
        String name = asString(params.get("name"));
        String uri = asString(params.get("uri"));

        Mono<MCPResource> resourceMono;
        if (resourceId != null && !resourceId.isBlank()) {
            try {
                resourceMono = resourceRepository.findById(UUID.fromString(resourceId));
            } catch (IllegalArgumentException ex) {
                return Mono.just(createErrorResponse(request.getId(), MCPError.INVALID_PARAMS, "Invalid resourceId format"));
            }
        } else if (name != null && !name.isBlank()) {
            resourceMono = resourceRepository.findByName(name);
        } else if (uri != null && !uri.isBlank()) {
            resourceMono = resourceRepository.findAll()
                .filter(r -> r.getUri() != null && uri.equals(r.getUri()))
                .next();
        } else {
            return Mono.just(createErrorResponse(request.getId(), MCPError.INVALID_PARAMS,
                "resourceId or name or uri is required"));
        }

        return resourceMono
            .switchIfEmpty(Mono.error(new IllegalArgumentException("Resource not found")))
            .filter(resource -> Boolean.TRUE.equals(resource.getIsAvailable()))
            .switchIfEmpty(Mono.error(new IllegalStateException("Resource is unavailable")))
            .flatMap(resource -> {
                resource.setAccessCount((resource.getAccessCount() != null ? resource.getAccessCount() : 0L) + 1L);
                resource.setLastAccessedAt(java.time.LocalDateTime.now());
                return resourceRepository.save(resource)
                    .map(saved -> {
                        Map<String, Object> result = new HashMap<>();
                        result.put("resource", toResourceDetail(saved));
                        return createSuccessResponse(request.getId(), result);
                    });
            })
            .onErrorResume(error -> Mono.just(createErrorResponse(request.getId(), MCPError.INVALID_PARAMS, error.getMessage())));
    }
    
    /**
     * Handle prompts/list
     */
    private Mono<MCPMessage> handlePromptsList(MCPMessage request) {
        return promptRepository.findByIsActive(true)
            .map(this::toPromptSummary)
            .collectList()
            .map(prompts -> {
                Map<String, Object> result = new HashMap<>();
                result.put("prompts", prompts);
                return createSuccessResponse(request.getId(), result);
            });
    }
    
    /**
     * Handle prompts/get
     */
    private Mono<MCPMessage> handlePromptGet(MCPMessage request) {
        Map<String, Object> params = request.getParams() != null ? request.getParams() : Map.of();
        String name = asString(params.get("name"));
        String promptId = asString(params.get("promptId"));

        Mono<MCPPrompt> promptMono;
        if (name != null && !name.isBlank()) {
            promptMono = promptRepository.findByName(name);
        } else if (promptId != null && !promptId.isBlank()) {
            try {
                promptMono = promptRepository.findById(UUID.fromString(promptId));
            } catch (IllegalArgumentException ex) {
                return Mono.just(createErrorResponse(request.getId(), MCPError.INVALID_PARAMS, "Invalid promptId format"));
            }
        } else {
            return Mono.just(createErrorResponse(request.getId(), MCPError.INVALID_PARAMS, "name or promptId is required"));
        }

        return promptMono
            .switchIfEmpty(Mono.error(new IllegalArgumentException("Prompt not found")))
            .filter(prompt -> Boolean.TRUE.equals(prompt.getIsActive()))
            .switchIfEmpty(Mono.error(new IllegalStateException("Prompt is inactive")))
            .flatMap(prompt -> {
                prompt.setUsageCount((prompt.getUsageCount() != null ? prompt.getUsageCount() : 0L) + 1L);
                prompt.setLastUsedAt(java.time.LocalDateTime.now());
                return promptRepository.save(prompt)
                    .map(saved -> {
                        Map<String, Object> result = new HashMap<>();
                        result.put("prompt", toPromptDetail(saved));
                        return createSuccessResponse(request.getId(), result);
                    });
            })
            .onErrorResume(error -> Mono.just(createErrorResponse(request.getId(), MCPError.INVALID_PARAMS, error.getMessage())));
    }
    
    /**
     * Handle completion/complete
     */
    private Mono<MCPMessage> handleCompletion(MCPMessage request) {
        Map<String, Object> result = new HashMap<>();
        result.put("completion", "Completion result placeholder");
        return Mono.just(createSuccessResponse(request.getId(), result));
    }
    
    /**
     * Create success response
     */
    private MCPMessage createSuccessResponse(String requestId, Object result) {
        return MCPMessage.builder()
            .version("1.0.0")
            .type("response")
            .id(requestId)
            .result(result)
            .build();
    }
    
    /**
     * Create error response
     */
    private MCPMessage createErrorResponse(String requestId, int errorCode, String message) {
        MCPError error = MCPError.builder()
            .code(errorCode)
            .message(message)
            .build();
        
        return MCPMessage.builder()
            .version("1.0.0")
            .type("error")
            .id(requestId)
            .error(error)
            .build();
    }

    private Map<String, Object> toResourceSummary(MCPResource resource) {
        Map<String, Object> item = new HashMap<>();
        item.put("resourceId", resource.getResourceId());
        item.put("name", resource.getName());
        item.put("resourceType", resource.getResourceType());
        item.put("uri", resource.getUri());
        item.put("contentType", resource.getContentType());
        item.put("isPublic", resource.getIsPublic());
        return item;
    }

    private Map<String, Object> toResourceDetail(MCPResource resource) {
        Map<String, Object> item = toResourceSummary(resource);
        item.put("metadata", resource.getMetadata());
        item.put("resourceData", resource.getResourceData());
        item.put("accessCount", resource.getAccessCount());
        item.put("lastAccessedAt", resource.getLastAccessedAt());
        return item;
    }

    private Map<String, Object> toPromptSummary(MCPPrompt prompt) {
        Map<String, Object> item = new HashMap<>();
        item.put("promptId", prompt.getPromptId());
        item.put("name", prompt.getName());
        item.put("description", prompt.getDescription());
        item.put("category", prompt.getCategory());
        item.put("outputFormat", prompt.getOutputFormat());
        return item;
    }

    private Map<String, Object> toPromptDetail(MCPPrompt prompt) {
        Map<String, Object> item = toPromptSummary(prompt);
        item.put("template", prompt.getTemplate());
        item.put("variables", prompt.getVariables());
        item.put("inputSchema", prompt.getInputSchema());
        item.put("usageCount", prompt.getUsageCount());
        item.put("lastUsedAt", prompt.getLastUsedAt());
        return item;
    }

    private String asString(Object value) {
        return value != null ? String.valueOf(value) : null;
    }
}
