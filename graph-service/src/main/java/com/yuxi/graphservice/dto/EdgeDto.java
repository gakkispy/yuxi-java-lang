package com.yuxi.graphservice.dto;

import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Edge DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EdgeDto {
    private String id;
    private String sourceId;
    private String targetId;
    private String relationship;
    private Map<String, Object> properties;
}
