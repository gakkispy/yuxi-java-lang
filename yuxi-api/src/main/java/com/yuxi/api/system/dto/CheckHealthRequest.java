package com.yuxi.api.system.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class CheckHealthRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Boolean checkDependencies;
}
