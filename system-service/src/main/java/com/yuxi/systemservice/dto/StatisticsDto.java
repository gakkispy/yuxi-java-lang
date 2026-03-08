package com.yuxi.systemservice.dto;

import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * System Statistics DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StatisticsDto {
    
    private Long totalUsers;
    private Long totalKnowledgeBases;
    private Long totalFiles;
    private Long totalChats;
    private Long activeTasks;
    private Map<String, Long> serviceRequests;
    private Map<String, Double> serviceAvgLatency;
}
