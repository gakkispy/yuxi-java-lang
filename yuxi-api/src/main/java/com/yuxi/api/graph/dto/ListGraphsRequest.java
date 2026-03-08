package com.yuxi.api.graph.dto;

import java.io.Serializable;

import com.yuxi.api.common.PaginationRequest;

import lombok.Data;

@Data
public class ListGraphsRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Integer userId;
    private String kbId;
    private PaginationRequest pagination;
}
