package com.yuxi.systemservice.dto;

import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Update Model Provider Request
 */
@Data
public class UpdateModelProviderRequest {
    
    private String id; // Optional for create
    
    @NotBlank(message = "Provider name is required")
    private String name;
    
    @NotBlank(message = "Provider type is required")
    private String providerType;
    
    @NotBlank(message = "Base URL is required")
    private String baseUrl;
    
    @NotBlank(message = "API key is required")
    private String apiKey;
    
    @NotNull(message = "Models list is required")
    private List<String> models;
    
    private Boolean isActive;
    
    private Map<String, String> config;
}
