package com.yuxi.chatservice.dto.agent;

import com.yuxi.api.agent.dto.AgentInfo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Chat service local response payload for get agent info endpoint.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GetAgentInfoDataDto {

    private AgentInfo agent;
}
