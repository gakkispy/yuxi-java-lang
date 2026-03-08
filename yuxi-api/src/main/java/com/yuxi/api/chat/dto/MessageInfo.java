package com.yuxi.api.chat.dto;

import java.io.Serializable;
import java.util.List;

import lombok.Data;

@Data
public class MessageInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String messageId;
    private String role;
    private String content;
    private String createdAt;
    private List<String> sources;
}
