package com.yuxi.api.chat.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class SessionInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String sessionId;
    private String userId;
    private String agentId;
    private String title;
    private String lastMessage;
    private String createdAt;
    private String updatedAt;
}
