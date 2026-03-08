package com.yuxi.chatservice.dto.agent;

import java.util.List;

import com.yuxi.api.agent.dto.AgentInfo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Chat service local response payload for list agents endpoint.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ListAgentsDataDto {

    private List<AgentInfo> agents;
}
