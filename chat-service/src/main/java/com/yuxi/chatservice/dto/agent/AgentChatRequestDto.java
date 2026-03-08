package com.yuxi.chatservice.dto.agent;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentChatRequestDto {

    @NotBlank(message = "query cannot be blank")
    private String query;

    @Builder.Default
    private Map<String, Object> config = Map.of();

    @Builder.Default
    private Map<String, Object> meta = Map.of();

    @JsonProperty("image_content")
    private String imageContent;
}
