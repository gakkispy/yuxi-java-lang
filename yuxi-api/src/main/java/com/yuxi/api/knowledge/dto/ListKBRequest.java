package com.yuxi.api.knowledge.dto;

import java.io.Serializable;

import com.yuxi.api.common.PaginationRequest;

import lombok.Data;

@Data
public class ListKBRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Integer userId;
    private String kbType;
    private PaginationRequest pagination;
}
