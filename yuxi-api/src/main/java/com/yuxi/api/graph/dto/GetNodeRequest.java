package com.yuxi.api.graph.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class GetNodeRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String graphId;
    private String nodeId;
}
