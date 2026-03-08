package com.yuxi.api.system.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

import lombok.Data;

@Data
public class UpdateProviderRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Integer id;
    private String name;
    private String providerType;
    private String baseUrl;
    private String apiKey;
    private List<String> models;
    private Boolean isActive;
    private Map<String, String> config;
    private Integer userId;
}
