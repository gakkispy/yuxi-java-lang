package com.yuxi.api.graph.dto;

import java.io.Serializable;
import java.util.Map;

import lombok.Data;

@Data
public class EdgeInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String edgeId;
    private String sourceNodeId;
    private String targetNodeId;
    private String relationshipType;
    private Map<String, Object> properties;
}
