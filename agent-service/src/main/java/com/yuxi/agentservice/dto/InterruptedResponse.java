package com.yuxi.agentservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterruptedResponse {
    private String threadId;
    private String action;
    private String reason;
    private boolean requiresApproval;
}
