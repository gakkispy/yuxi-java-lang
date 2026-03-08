package com.yuxi.api.system.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;

import lombok.Data;

@Data
public class UpdateProviderResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private String id;
}
