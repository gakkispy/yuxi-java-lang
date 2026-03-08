package com.yuxi.chatservice.dto;

import java.util.List;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Chat Response DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatResponseDto {
    
    private String sessionId;
    private String messageId;
    private String content;
    private String role; // "user", "assistant", "system"
    private Boolean isComplete;
    private List<String> sources;
    private Map<String, String> metadata;
}
