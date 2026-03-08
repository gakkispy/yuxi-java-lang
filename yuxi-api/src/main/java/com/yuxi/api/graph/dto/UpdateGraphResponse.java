package com.yuxi.api.graph.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;

import lombok.Data;

@Data
public class UpdateGraphResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private String graphId;
    private String name;
    private String description;
    private String updatedAt;
}
