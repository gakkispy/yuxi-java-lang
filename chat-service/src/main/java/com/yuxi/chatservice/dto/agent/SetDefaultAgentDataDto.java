package com.yuxi.chatservice.dto.agent;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SetDefaultAgentDataDto {

    private Boolean success;

    @JsonProperty("default_agent_id")
    private String defaultAgentId;
}
