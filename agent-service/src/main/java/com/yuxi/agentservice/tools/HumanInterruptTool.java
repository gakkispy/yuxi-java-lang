package com.yuxi.agentservice.tools;

import org.springframework.stereotype.Component;

import dev.langchain4j.agent.tool.Tool;

@Component
public class HumanInterruptTool {

    @Tool("Request human approval for sensitive operations. Use this when an action requires explicit user confirmation.")
    public String requestApproval(String action, String reason) {
        String safeAction = action == null ? "unspecified_action" : action;
        String safeReason = reason == null ? "no_reason_provided" : reason;
        return "PENDING|action=" + safeAction + "|reason=" + safeReason;
    }
}
