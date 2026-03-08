package com.yuxi.systemservice.service;

import java.util.HashMap;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.yuxi.systemservice.dto.StatisticsDto;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Statistics Service
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class StatisticsService {
    
    private final JdbcTemplate jdbcTemplate;
    
    /**
     * Get system statistics
     */
    public StatisticsDto getStatistics(String timeRange) {
        // Note: This is a simplified implementation
        // In production, you would query actual data from different services
        
        long totalUsers = queryCount("user_schema.users");
        long totalKnowledgeBases = 0; // Would query knowledge service DB
        long totalFiles = 0; // Would query knowledge service DB
        long totalChats = 0; // Would query chat service DB
        long activeTasks = 0; // Would query task service DB
        
        Map<String, Long> serviceRequests = new HashMap<>();
        serviceRequests.put("auth-service", 0L);
        serviceRequests.put("user-service", 0L);
        serviceRequests.put("system-service", 0L);
        
        Map<String, Double> serviceAvgLatency = new HashMap<>();
        serviceAvgLatency.put("auth-service", 0.0);
        serviceAvgLatency.put("user-service", 0.0);
        serviceAvgLatency.put("system-service", 0.0);
        
        return StatisticsDto.builder()
            .totalUsers(totalUsers)
            .totalKnowledgeBases(totalKnowledgeBases)
            .totalFiles(totalFiles)
            .totalChats(totalChats)
            .activeTasks(activeTasks)
            .serviceRequests(serviceRequests)
            .serviceAvgLatency(serviceAvgLatency)
            .build();
    }
    
    /**
     * Query count from table
     */
    private long queryCount(String tableName) {
        try {
            Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + tableName, Long.class);
            return count != null ? count : 0L;
        } catch (Exception e) {
            log.warn("Failed to query count from {}: {}", tableName, e.getMessage());
            return 0L;
        }
    }
}
