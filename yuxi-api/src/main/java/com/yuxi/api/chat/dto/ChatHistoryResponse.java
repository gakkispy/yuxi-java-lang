package com.yuxi.api.chat.dto;

import java.io.Serializable;
import java.util.List;

import com.yuxi.api.common.Status;

import lombok.Data;

@Data
public class ChatHistoryResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private List<MessageInfo> messages;
}
