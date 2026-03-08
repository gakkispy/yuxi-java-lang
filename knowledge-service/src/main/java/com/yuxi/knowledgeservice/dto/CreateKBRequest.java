package com.yuxi.knowledgeservice.dto;

import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * Create Knowledge Base Request DTO
 */
@Data
public class CreateKBRequest {
    
    @NotBlank(message = "Name is required")
    private String name;
    
    private String description;
    
    @NotBlank(message = "KB type is required")
    private String kbType = "milvus";
    
    private Map<String, String> config;

    private Integer userId;
}
