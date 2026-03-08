package com.yuxi.api.knowledge.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;

import lombok.Data;

@Data
public class ProcessDocumentResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private String taskId;
    private String taskStatus;
}
