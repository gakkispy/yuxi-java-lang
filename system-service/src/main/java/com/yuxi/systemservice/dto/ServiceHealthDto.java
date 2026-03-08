package com.yuxi.systemservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Service Health DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceHealthDto {
    
    private String service;
    private Boolean healthy;
    private String message;
    private Long responseTimeMs;
}
