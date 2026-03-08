package com.yuxi.api.graph.dto;

import java.io.Serializable;
import java.util.List;

import com.yuxi.api.common.PaginationMeta;
import com.yuxi.api.common.Status;

import lombok.Data;

@Data
public class ListGraphsResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private List<GraphInfo> graphs;
    private PaginationMeta pagination;
}
