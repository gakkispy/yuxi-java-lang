package com.yuxi.api.chat.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class ListSessionsRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String userId;
    private Integer page;
    private Integer pageSize;
}
