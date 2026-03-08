package com.yuxi.api.system;

import com.yuxi.api.system.dto.*;

/**
 * System Service Interface
 */
public interface SystemService {
    
    /**
     * Get system configuration by category
     */
    GetConfigResponse getConfig(GetConfigRequest request);
    
    /**
     * Update system configuration
     */
    UpdateConfigResponse updateConfig(UpdateConfigRequest request);
    
    /**
     * List model providers
     */
    ListProvidersResponse listModelProviders(ListProvidersRequest request);
    
    /**
     * Update or create model provider
     */
    UpdateProviderResponse updateModelProvider(UpdateProviderRequest request);
    
    /**
     * Delete model provider
     */
    DeleteProviderResponse deleteModelProvider(DeleteProviderRequest request);
    
    /**
     * Check system health
     */
    CheckHealthResponse checkHealth(CheckHealthRequest request);
    
    /**
     * Get system statistics
     */
    GetStatisticsResponse getStatistics(GetStatisticsRequest request);
}
