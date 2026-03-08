package com.yuxi.api.graph.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class CreateGraphRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String name;
    private String description;
    private String kbId;
    private Integer userId;
}
