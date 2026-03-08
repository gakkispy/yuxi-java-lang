package com.yuxi.systemservice.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Health Response DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HealthResponseDto {
    
    private Boolean overallHealthy;
    private List<ServiceHealthDto> services;
    private String version;
    private String uptime;
}
