package com.yuxi.api.chat.dto;

import java.io.Serializable;
import java.util.List;

import com.yuxi.api.common.Status;

import lombok.Data;

@Data
public class StreamChatResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private String messageId;
    private String content;
    private String role;
    private Boolean isComplete;
    private List<String> sources;
}
