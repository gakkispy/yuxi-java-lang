package com.yuxi.chatservice.dto;

import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Create Session Request DTO
 */
@Data
public class CreateSessionRequest {
    
    @NotNull(message = "User ID is required")
    private Integer userId;
    
    @NotBlank(message = "Agent ID is required")
    private String agentId;
    
    private String title;
    
    private Map<String, String> config;
}
