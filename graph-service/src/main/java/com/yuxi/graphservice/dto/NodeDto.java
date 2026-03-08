package com.yuxi.graphservice.dto;

import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Node DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NodeDto {
    private String id;
    private String label;
    private Map<String, Object> properties;
}
