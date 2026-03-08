package com.yuxi.api.agent.dto;

import java.io.Serializable;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Execute Agent Sync Request
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteAgentSyncRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String agentId;
    private String message;
    private String sessionId;
    private Integer userId;
    private String provider;
    private String modelName;
    private String model;
    private String systemPrompt;
    private List<String> knowledgeBaseIds;
    private List<Attachment> attachments;
    private List<String> tools;
    private List<String> mcps;
    private Boolean done;
}
