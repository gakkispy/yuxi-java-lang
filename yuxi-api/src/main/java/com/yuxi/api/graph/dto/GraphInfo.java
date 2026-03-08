package com.yuxi.api.graph.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class GraphInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String graphId;
    private String name;
    private String description;
    private String kbId;
    private Integer nodeCount;
    private Integer edgeCount;
    private String createdAt;
    private String updatedAt;
}
