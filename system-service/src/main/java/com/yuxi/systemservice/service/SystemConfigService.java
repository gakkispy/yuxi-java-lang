package com.yuxi.systemservice.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.systemservice.entity.SystemConfig;
import com.yuxi.systemservice.repository.SystemConfigRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * System Configuration Service
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SystemConfigService {
    
    private final SystemConfigRepository configRepository;
    
    /**
     * Get configuration by category
     */
    public Map<String, String> getConfig(String category) {
        List<SystemConfig> configs;
        
        if (category == null || category.isEmpty()) {
            configs = configRepository.findAll();
        } else {
            configs = configRepository.findByCategory(category);
        }
        
        Map<String, String> result = new HashMap<>();
        for (SystemConfig config : configs) {
            result.put(config.getConfigKey(), config.getConfigValue());
        }
        
        return result;
    }
    
    /**
     * Update configuration
     */
    @Transactional
    public Map<String, String> updateConfig(String category, Map<String, String> configMap, Integer userId) {
        if (category == null || category.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "Category is required");
        }
        
        for (Map.Entry<String, String> entry : configMap.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            
            SystemConfig config = configRepository.findByCategoryAndConfigKey(category, key)
                .orElse(new SystemConfig());
            
            config.setCategory(category);
            config.setConfigKey(key);
            config.setConfigValue(value);
            config.setUpdatedBy(userId);
            
            configRepository.save(config);
        }
        
        log.info("Configuration updated: category={}, keys={}, userId={}", 
            category, configMap.keySet(), userId);
        
        return getConfig(category);
    }
    
    /**
     * Get specific config value
     */
    public String getConfigValue(String category, String key) {
        return configRepository.findByCategoryAndConfigKey(category, key)
            .map(SystemConfig::getConfigValue)
            .orElse(null);
    }
    
    /**
     * Delete config
     */
    @Transactional
    public void deleteConfig(String category, String key) {
        configRepository.deleteByCategoryAndConfigKey(category, key);
        log.info("Configuration deleted: category={}, key={}", category, key);
    }
}
