package com.yuxi.knowledgeservice.dto;

import java.time.LocalDateTime;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Knowledge Base Response DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KBResponseDto {
    
    private String dbId;
    private String name;
    private String description;
    private String kbType;
    private Integer userId;
    private Integer fileCount;
    private Map<String, Object> shareConfig;
    private Map<String, Object> additionalParams;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
