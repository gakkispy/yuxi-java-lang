package com.yuxi.knowledgeservice.dto;

import java.util.Map;

import lombok.Data;

/**
 * Update Knowledge Base Request DTO
 */
@Data
public class UpdateKBRequest {
    
    private String name;
    private String description;
    private Map<String, String> config;
}
