package com.yuxi.knowledgeservice.dto;

import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * Process Document Request DTO
 */
@Data
public class ProcessDocumentRequest {
    
    @NotBlank(message = "File ID is required")
    private String fileId;
    
    private String parserType = "default"; // "default", "paddlex", "mineru"
    
    private Map<String, String> options;
}
