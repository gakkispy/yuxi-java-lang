package com.yuxi.graphservice.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Subgraph DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubgraphDto {
    private List<NodeDto> nodes;
    private List<EdgeDto> edges;
}
