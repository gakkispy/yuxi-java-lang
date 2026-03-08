package com.yuxi.chatservice.dto.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentStateDataDto {

    private String agentId;

    private String threadId;

    private Integer messageCount;

    private Boolean completed;
}
