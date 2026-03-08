package com.yuxi.api.chat.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;

import lombok.Data;

@Data
public class CreateSessionResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private String sessionId;
    private String title;
    private String agentId;
    private String createdAt;
}
