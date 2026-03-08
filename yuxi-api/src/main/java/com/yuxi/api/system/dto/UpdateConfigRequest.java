package com.yuxi.api.system.dto;

import java.io.Serializable;
import java.util.Map;

import lombok.Data;

@Data
public class UpdateConfigRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String category;
    private Map<String, String> config;
    private Integer userId;
}
