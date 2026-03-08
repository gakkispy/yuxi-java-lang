package com.yuxi.chatservice.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class MessageFeedbackResponseDto {
    private Long id;

    @JsonProperty("message_id")
    private String messageId;

    private String rating;
    private String reason;

    @JsonProperty("created_at")
    private String createdAt;
}
