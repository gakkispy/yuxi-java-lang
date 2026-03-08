package com.yuxi.api.agent.dto;

import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Check Provider Request
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckProviderRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String provider;
}
