package com.yuxi.api.graph.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;

import lombok.Data;

@Data
public class GetGraphResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private String graphId;
    private String name;
    private String description;
    private String kbId;
    private Integer nodeCount;
    private Integer edgeCount;
    private String createdAt;
    private String updatedAt;
}
