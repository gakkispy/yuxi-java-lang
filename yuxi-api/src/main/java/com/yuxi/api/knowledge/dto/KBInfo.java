package com.yuxi.api.knowledge.dto;

import java.io.Serializable;
import java.util.Map;

import lombok.Data;

@Data
public class KBInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String dbId;
    private String name;
    private String description;
    private String kbType;
    private Map<String, String> config;
    private Integer userId;
    private String createdAt;
    private String updatedAt;
}
