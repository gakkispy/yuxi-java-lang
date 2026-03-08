package com.yuxi.chatservice.dto;

import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Chat Request DTO
 */
@Data
public class ChatRequestDto {
    
    @NotBlank(message = "Session ID is required")
    private String sessionId;
    
    @NotBlank(message = "Message is required")
    private String message;
    
    @NotNull(message = "User ID is required")
    private Integer userId;
    
    @NotBlank(message = "Agent ID is required")
    private String agentId;
    
    private List<String> knowledgeBaseIds;

    private String modelProvider;

    private String modelName;

    private String model;

    private String systemPrompt;

    private List<String> tools;

    private List<String> mcps;
    
    private Boolean stream = true;
    
    private Map<String, String> metadata;
}
