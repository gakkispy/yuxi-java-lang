package com.yuxi.chatservice.dto;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ThreadCreateRequestDto {

    private String title;

    @NotBlank(message = "agent_id is required")
    @JsonProperty("agent_id")
    private String agentId;

    private Map<String, Object> metadata;
}
