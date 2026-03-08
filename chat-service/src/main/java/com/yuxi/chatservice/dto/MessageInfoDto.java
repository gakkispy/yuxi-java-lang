package com.yuxi.chatservice.dto;

import java.time.LocalDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Message Info DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageInfoDto {
    
    private String messageId;
    private String role;
    private String content;
    private List<String> sources;
    private LocalDateTime createdAt;
}
