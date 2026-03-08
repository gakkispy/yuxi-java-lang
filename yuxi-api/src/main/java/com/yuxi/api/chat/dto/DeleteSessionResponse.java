package com.yuxi.api.chat.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;

import lombok.Data;

@Data
public class DeleteSessionResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
}
