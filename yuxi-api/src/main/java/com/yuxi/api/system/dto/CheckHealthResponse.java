package com.yuxi.api.system.dto;

import java.io.Serializable;
import java.util.List;

import com.yuxi.api.common.Status;

import lombok.Data;

@Data
public class CheckHealthResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private Boolean overallHealthy;
    private String version;
    private String uptime;
    private List<ServiceHealthInfo> services;
}
