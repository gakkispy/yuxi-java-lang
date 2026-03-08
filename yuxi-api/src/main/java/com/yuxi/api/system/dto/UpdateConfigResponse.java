package com.yuxi.api.system.dto;

import java.io.Serializable;
import java.util.Map;

import com.yuxi.api.common.Status;

import lombok.Data;

@Data
public class UpdateConfigResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private Map<String, String> config;
    private String updatedAt;
}
