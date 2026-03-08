package com.yuxi.api.agent.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Check Provider Response
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckProviderResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private Boolean available;
    private String provider;
}
