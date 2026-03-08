package com.yuxi.api.graph.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class UpdateGraphRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String graphId;
    private String name;
    private String description;
}
