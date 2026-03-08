package com.yuxi.api.knowledge.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class DeleteKBRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String dbId;
}
