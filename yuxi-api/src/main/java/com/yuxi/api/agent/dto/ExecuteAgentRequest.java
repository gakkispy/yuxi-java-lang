/*
 * @Date: 2026-02-03 11:10:38
 * @LastEditors: gakkispy &&
import java.util.List; yaosenjun@live.cn
 * @LastEditTime: 2026-02-13 08:40:38
 * @FilePath: /Yuxi-Know/java/yuxi-api/src/main/java/com/yuxi/api/agent/dto/ExecuteAgentRequest.java
 */
package com.yuxi.api.agent.dto;

import java.io.Serializable;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Execute Agent Request
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteAgentRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String agentId;
    private String message;
    private String sessionId;
    private Integer userId;
    private String model;
    private String systemPrompt;
    private List<String> knowledgeBaseIds;
    private List<Attachment> attachments;
}
