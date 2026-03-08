package com.yuxi.api.system.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class ServiceHealthInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String service;
    private Boolean healthy;
    private String message;
    private Long responseTimeMs;
}
