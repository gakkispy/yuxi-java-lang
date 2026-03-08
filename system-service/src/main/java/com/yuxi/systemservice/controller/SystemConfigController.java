package com.yuxi.systemservice.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.common.dto.Result;
import com.yuxi.systemservice.service.SystemConfigService;

import lombok.RequiredArgsConstructor;

/**
 * System Configuration REST Controller
 */
@RestController
@RequestMapping("/api/system/config")
@RequiredArgsConstructor
public class SystemConfigController {
    
    private final SystemConfigService configService;
    
    /**
     * Get configuration
     */
    @GetMapping
    public Result<Map<String, String>> getConfig(@RequestParam(required = false) String category) {
        Map<String, String> config = configService.getConfig(category);
        return Result.success(config);
    }
    
    /**
     * Update configuration
     */
    @PutMapping
    public Result<Map<String, String>> updateConfig(
            @RequestParam String category,
            @RequestBody Map<String, String> config,
            @RequestHeader("x-user-id") Integer userId) {
        Map<String, String> result = configService.updateConfig(category, config, userId);
        return Result.success(result);
    }
    
    /**
     * Get specific config value
     */
    @GetMapping("/{category}/{key}")
    public Result<String> getConfigValue(
            @PathVariable String category,
            @PathVariable String key) {
        String value = configService.getConfigValue(category, key);
        return Result.success(value);
    }
    
    /**
     * Delete config
     */
    @DeleteMapping("/{category}/{key}")
    public Result<Void> deleteConfig(
            @PathVariable String category,
            @PathVariable String key) {
        configService.deleteConfig(category, key);
        return Result.success();
    }
}
