package com.yuxi.chatservice.dto.agent;

import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentRuntimeConfigDataDto {

    private Boolean success;

    private String message;

    private Map<String, Object> config;
}
