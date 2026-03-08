package com.yuxi.chatservice.dto.agent;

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
public class SetDefaultAgentRequestDto {

    @NotBlank(message = "agent_id cannot be blank")
    @JsonProperty("agent_id")
    private String agentId;
}
