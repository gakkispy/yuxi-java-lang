package com.yuxi.graphservice.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Graph DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GraphDto {
    private String graphId;
    private String name;
    private String description;
    private String kbId;
    private Integer nodeCount;
    private Integer edgeCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
