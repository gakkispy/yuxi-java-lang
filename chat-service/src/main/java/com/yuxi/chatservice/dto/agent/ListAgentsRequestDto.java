package com.yuxi.chatservice.dto.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Chat service local request DTO for listing agents.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ListAgentsRequestDto {

    @Builder.Default
    private Boolean enabledOnly = Boolean.TRUE;
}
