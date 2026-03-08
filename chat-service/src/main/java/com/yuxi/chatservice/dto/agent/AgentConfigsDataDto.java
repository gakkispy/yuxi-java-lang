package com.yuxi.chatservice.dto.agent;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentConfigsDataDto {

    private List<AgentConfigDto> configs;
}
