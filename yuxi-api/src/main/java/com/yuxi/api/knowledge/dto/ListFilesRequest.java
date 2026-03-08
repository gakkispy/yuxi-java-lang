package com.yuxi.api.knowledge.dto;

import java.io.Serializable;

import com.yuxi.api.common.PaginationRequest;

import lombok.Data;

@Data
public class ListFilesRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String dbId;
    private String status;
    private PaginationRequest pagination;
}
