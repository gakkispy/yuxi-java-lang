package com.yuxi.agentservice.subagent;

import com.yuxi.agentservice.state.ChatbotState;
import com.yuxi.agentservice.state.SubAgentState;

/**
 * Minimal contract for sub-agent execution.
 */
public interface SubAgentExecutor {

    /**
     * Unique sub-agent identifier.
     */
    String getSubAgentId();

    /**
     * Whether this sub-agent supports the requested task type.
     */
    boolean supports(String taskType);

    /**
     * Execute sub-agent with reusable state payload.
     */
    SubAgentState execute(SubAgentState request, ChatbotState parentState);
}
