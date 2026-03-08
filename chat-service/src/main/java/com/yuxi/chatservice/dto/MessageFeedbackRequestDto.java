package com.yuxi.chatservice.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class MessageFeedbackRequestDto {

    @NotBlank(message = "rating is required")
    private String rating;

    private String reason;
}
