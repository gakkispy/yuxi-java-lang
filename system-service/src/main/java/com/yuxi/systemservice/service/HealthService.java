package com.yuxi.systemservice.service;

import java.lang.management.ManagementFactory;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.yuxi.systemservice.dto.HealthResponseDto;
import com.yuxi.systemservice.dto.ServiceHealthDto;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Health Check Service
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class HealthService {
    
    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;
    
    @Value("${spring.application.version:1.0.0}")
    private String version;
    
    /**
     * Check health of all services
     */
    public HealthResponseDto checkHealth(boolean checkDependencies) {
        List<ServiceHealthDto> services = new ArrayList<>();
        boolean overallHealthy = true;
        
        // Always check self
        services.add(ServiceHealthDto.builder()
            .service("system-service")
            .healthy(true)
            .message("Running")
            .responseTimeMs(0L)
            .build());
        
        if (checkDependencies) {
            // Check PostgreSQL
            ServiceHealthDto dbHealth = checkDatabase();
            services.add(dbHealth);
            if (!dbHealth.getHealthy()) {
                overallHealthy = false;
            }
            
            // Can add more dependency checks here (Redis, Milvus, Neo4j, etc.)
        }
        
        // Get uptime
        long uptimeMs = ManagementFactory.getRuntimeMXBean().getUptime();
        String uptime = formatDuration(Duration.ofMillis(uptimeMs));
        
        return HealthResponseDto.builder()
            .overallHealthy(overallHealthy)
            .services(services)
            .version(version)
            .uptime(uptime)
            .build();
    }
    
    /**
     * Check database health
     */
    private ServiceHealthDto checkDatabase() {
        long startTime = System.currentTimeMillis();
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            long responseTime = System.currentTimeMillis() - startTime;
            
            return ServiceHealthDto.builder()
                .service("postgresql")
                .healthy(true)
                .message("Connected")
                .responseTimeMs(responseTime)
                .build();
        } catch (Exception e) {
            long responseTime = System.currentTimeMillis() - startTime;
            log.error("Database health check failed: {}", e.getMessage());
            
            return ServiceHealthDto.builder()
                .service("postgresql")
                .healthy(false)
                .message("Connection failed: " + e.getMessage())
                .responseTimeMs(responseTime)
                .build();
        }
    }
    
    /**
     * Format duration to human readable string
     */
    private String formatDuration(Duration duration) {
        long days = duration.toDays();
        long hours = duration.toHoursPart();
        long minutes = duration.toMinutesPart();
        long seconds = duration.toSecondsPart();
        
        if (days > 0) {
            return String.format("%dd %dh %dm", days, hours, minutes);
        } else if (hours > 0) {
            return String.format("%dh %dm %ds", hours, minutes, seconds);
        } else if (minutes > 0) {
            return String.format("%dm %ds", minutes, seconds);
        } else {
            return String.format("%ds", seconds);
        }
    }
}
