package com.yuxi.agentservice.agent;

import java.util.List;
import java.util.Map;

import com.yuxi.agentservice.state.Attachment;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AgentExecutionRequest {

    private String sessionId;
    private Long userId;
    private String message;
    private List<String> knowledgeBaseIds;

    private String provider;
    private String model;
    private String systemPrompt;
    private List<String> enabledTools;
    private List<String> enabledMcps;
    private List<Attachment> attachments;
    private Map<String, Object> metadata;
}
