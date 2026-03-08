package com.yuxi.api.graph.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class SemanticQueryRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private String graphId;
    private String keyword;
    private Double threshold;
    private Integer hops;
    private Integer maxNodes;
}
