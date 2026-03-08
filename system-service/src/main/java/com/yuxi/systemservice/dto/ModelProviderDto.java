package com.yuxi.systemservice.dto;

import java.util.List;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Model Provider DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModelProviderDto {
    
    private String id;
    private String name;
    private String providerType;
    private String baseUrl;
    private String apiKey; // Will be masked
    private List<String> models;
    private Boolean isActive;
    private Map<String, String> config;
    private String createdAt;
}
