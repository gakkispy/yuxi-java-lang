package com.yuxi.api.chat.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class StreamChatRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String sessionId;
    private String userId;
    private String message;
}
