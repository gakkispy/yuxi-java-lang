package com.yuxi.systemservice.controller;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.common.dto.Result;
import com.yuxi.systemservice.dto.HealthResponseDto;
import com.yuxi.systemservice.dto.StatisticsDto;
import com.yuxi.systemservice.service.HealthService;
import com.yuxi.systemservice.service.StatisticsService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Health and Statistics REST Controller
 */
@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
@Slf4j
public class SystemController {

    @Value("${logging.file.name:}")
    private String logFilePath;
    
    private final HealthService healthService;
    private final StatisticsService statisticsService;
    
    /**
     * Health check
     */
    @GetMapping("/health")
    public Result<HealthResponseDto> checkHealth(
            @RequestParam(name = "checkDependencies", defaultValue = "false") boolean checkDependencies) {
        HealthResponseDto health = healthService.checkHealth(checkDependencies);
        return Result.success(health);
    }
    
    /**
     * Get system statistics
     */
    @GetMapping("/statistics")
    public Result<StatisticsDto> getStatistics(
            @RequestParam(name = "timeRange", defaultValue = "24h") String timeRange) {
        StatisticsDto statistics = statisticsService.getStatistics(timeRange);
        return Result.success(statistics);
    }

    /**
     * Get system logs (tail of log file, optionally filtered by level).
     *
     * @param levels  comma-separated log levels to include, e.g. "INFO,ERROR" (default: all)
     * @param maxLines maximum number of lines to return (default: 1000)
     */
    @GetMapping("/logs")
    public Result<java.util.Map<String, Object>> getLogs(
            @RequestParam(name = "levels", required = false) String levels,
            @RequestParam(name = "maxLines", defaultValue = "1000") int maxLines) {

        if (logFilePath == null || logFilePath.isBlank()) {
            return Result.success(java.util.Map.of(
                    "log", "",
                    "message", "Log file path not configured (set logging.file.name)",
                    "lines", 0));
        }

        // Parse level filter
        Set<String> levelFilter = null;
        if (levels != null && !levels.isBlank()) {
            levelFilter = java.util.Arrays.stream(levels.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(String::toUpperCase)
                    .collect(Collectors.toSet());
        }

        java.io.File logFile = new java.io.File(logFilePath);
        if (!logFile.exists() || !logFile.isFile()) {
            return Result.success(java.util.Map.of(
                    "log", "",
                    "message", "Log file not found: " + logFilePath,
                    "lines", 0));
        }

        List<String> result = new ArrayList<>();
        try (RandomAccessFile raf = new RandomAccessFile(logFile, "r")) {
            long fileLength = raf.length();
            long pos = fileLength - 1;
            int newlineCount = 0;
            // Scan backwards to find the starting position for maxLines lines
            while (pos >= 0 && newlineCount < maxLines) {
                raf.seek(pos);
                if (raf.read() == '\n') {
                    newlineCount++;
                }
                pos--;
            }
            // Read from found position
            raf.seek(pos < 0 ? 0 : pos + 2);
            String line;
            while ((line = raf.readLine()) != null) {
                String decoded = new String(line.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1),
                        java.nio.charset.StandardCharsets.UTF_8);
                if (levelFilter == null || levelFilter.isEmpty()) {
                    result.add(decoded);
                } else {
                    // Log format: timestamp - LEVEL - logger - message
                    String[] parts = decoded.split(" - ", 3);
                    if (parts.length >= 2 && levelFilter.contains(parts[1].trim().toUpperCase())) {
                        result.add(decoded);
                    }
                }
            }
        } catch (IOException e) {
            log.error("Failed to read log file: {}", e.getMessage());
            return Result.success(java.util.Map.of(
                    "log", "",
                    "message", "Failed to read log file: " + e.getMessage(),
                    "lines", 0));
        }

        String log = String.join("\n", result);
        return Result.success(java.util.Map.of(
                "log", log,
                "message", "success",
                "lines", result.size(),
                "logFile", logFilePath));
    }
}
