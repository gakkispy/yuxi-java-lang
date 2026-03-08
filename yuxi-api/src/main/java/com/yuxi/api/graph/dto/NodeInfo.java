package com.yuxi.api.graph.dto;

import java.io.Serializable;
import java.util.Map;

import lombok.Data;

@Data
public class NodeInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String nodeId;
    private String label;
    private Map<String, Object> properties;
}
