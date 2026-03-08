package com.yuxi.chatservice.dto.agent;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentResumeRequestDto {

    @NotBlank(message = "thread_id cannot be blank")
    @JsonProperty("thread_id")
    private String threadId;

    @NotNull(message = "approved cannot be null")
    private Boolean approved;

    @Builder.Default
    private Map<String, Object> config = Map.of();
}
