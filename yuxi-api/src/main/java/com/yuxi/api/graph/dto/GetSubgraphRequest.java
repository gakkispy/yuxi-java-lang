package com.yuxi.api.graph.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class GetSubgraphRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String graphId;
    private String startNodeId;
    private Integer maxDepth;
    private Integer maxNodes;
}
