package com.yuxi.systemservice.dubbo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.dubbo.config.annotation.DubboService;

import com.yuxi.api.common.Status;
import com.yuxi.api.system.SystemService;
import com.yuxi.api.system.dto.CheckHealthRequest;
import com.yuxi.api.system.dto.CheckHealthResponse;
import com.yuxi.api.system.dto.DeleteProviderRequest;
import com.yuxi.api.system.dto.DeleteProviderResponse;
import com.yuxi.api.system.dto.GetConfigRequest;
import com.yuxi.api.system.dto.GetConfigResponse;
import com.yuxi.api.system.dto.GetStatisticsRequest;
import com.yuxi.api.system.dto.GetStatisticsResponse;
import com.yuxi.api.system.dto.ListProvidersRequest;
import com.yuxi.api.system.dto.ListProvidersResponse;
import com.yuxi.api.system.dto.ProviderInfo;
import com.yuxi.api.system.dto.ServiceHealthInfo;
import com.yuxi.api.system.dto.UpdateConfigRequest;
import com.yuxi.api.system.dto.UpdateConfigResponse;
import com.yuxi.api.system.dto.UpdateProviderRequest;
import com.yuxi.api.system.dto.UpdateProviderResponse;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.systemservice.dto.HealthResponseDto;
import com.yuxi.systemservice.dto.ModelProviderDto;
import com.yuxi.systemservice.dto.StatisticsDto;
import com.yuxi.systemservice.dto.UpdateModelProviderRequest;
import com.yuxi.systemservice.service.HealthService;
import com.yuxi.systemservice.service.ModelProviderService;
import com.yuxi.systemservice.service.StatisticsService;
import com.yuxi.systemservice.service.SystemConfigService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * System Dubbo Service Implementation
 */
@Slf4j
@DubboService(version = "1.0.0", group = "yuxi-know")
@RequiredArgsConstructor
public class SystemDubboServiceImpl implements SystemService {
    
    private final SystemConfigService configService;
    private final ModelProviderService providerService;
    private final HealthService healthService;
    private final StatisticsService statisticsService;
    
    @Override
    public GetConfigResponse getConfig(GetConfigRequest request) {
        try {
            log.info("Getting config: category={}", request.getCategory());
            
            Map<String, String> config = configService.getConfig(request.getCategory());
            
            GetConfigResponse response = new GetConfigResponse();
            response.setStatus(Status.success());
            response.setConfig(config != null ? new HashMap<>(config) : new HashMap<>());
            response.setUpdatedAt("");
            
            log.info("Retrieved {} config entries", config != null ? config.size() : 0);
            return response;
            
        } catch (Exception e) {
            log.error("Error getting config", e);
            GetConfigResponse response = new GetConfigResponse();
            response.setStatus(Status.error(ErrorCode.FAILED_TO_GET_CONFIG.getCode(), "Failed to get config: " + e.getMessage()));
            response.setConfig(new HashMap<>());
            return response;
        }
    }
    
    @Override
    public UpdateConfigResponse updateConfig(UpdateConfigRequest request) {
        try {
            log.info("Updating config: category={}, userId={}", request.getCategory(), request.getUserId());
            
            Map<String, String> result = configService.updateConfig(
                request.getCategory(),
                request.getConfig(),
                request.getUserId()
            );
            
            UpdateConfigResponse response = new UpdateConfigResponse();
            response.setStatus(Status.success());
            response.setConfig(result != null ? new HashMap<>(result) : new HashMap<>());
            response.setUpdatedAt("");
            
            log.info("Config updated successfully");
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error updating config: {}", e.getMessage());
            UpdateConfigResponse response = new UpdateConfigResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            response.setConfig(new HashMap<>());
            return response;
        } catch (Exception e) {
            log.error("Error updating config", e);
            UpdateConfigResponse response = new UpdateConfigResponse();
            response.setStatus(Status.error(ErrorCode.FAILED_TO_UPDATE_CONFIG.getCode(), "Failed to update config: " + e.getMessage()));
            response.setConfig(new HashMap<>());
            return response;
        }
    }
    
    @Override
    public ListProvidersResponse listModelProviders(ListProvidersRequest request) {
        try {
            log.info("Listing model providers: type={}", request.getProviderType());
            
            List<ModelProviderDto> providers = providerService.listProviders(request.getProviderType());
            
            List<ProviderInfo> providerInfos = providers.stream()
                .map(dto -> {
                    ProviderInfo info = new ProviderInfo();
                    info.setName(dto.getName());
                    info.setProviderType(dto.getProviderType());
                    info.setBaseUrl(dto.getBaseUrl());
                    info.setApiKey(dto.getApiKey());
                    info.setModels(dto.getModels() != null ? new ArrayList<>(dto.getModels()) : new ArrayList<>());
                    info.setIsActive(dto.getIsActive());
                    info.setConfig(dto.getConfig() != null ? new HashMap<>(dto.getConfig()) : new HashMap<>());
                    info.setCreatedAt(dto.getCreatedAt());
                    return info;
                })
                .toList();
            
            ListProvidersResponse response = new ListProvidersResponse();
            response.setStatus(Status.success());
            response.setProviders(providerInfos);
            
            log.info("Retrieved {} providers", providerInfos.size());
            return response;
            
        } catch (Exception e) {
            log.error("Error listing providers", e);
            ListProvidersResponse response = new ListProvidersResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to list providers: " + e.getMessage()));
            response.setProviders(new ArrayList<>());
            return response;
        }
    }
    
    @Override
    public UpdateProviderResponse updateModelProvider(UpdateProviderRequest request) {
        try {
            log.info("Updating model provider: name={}, type={}", request.getName(), request.getProviderType());
            
            UpdateModelProviderRequest internalRequest = new UpdateModelProviderRequest();
            internalRequest.setName(request.getName());
            internalRequest.setProviderType(request.getProviderType());
            internalRequest.setBaseUrl(request.getBaseUrl());
            internalRequest.setApiKey(request.getApiKey());
            internalRequest.setModels(request.getModels() != null ? new ArrayList<>(request.getModels()) : new ArrayList<>());
            internalRequest.setIsActive(request.getIsActive());
            internalRequest.setConfig(request.getConfig() != null ? new HashMap<>(request.getConfig()) : new HashMap<>());
            
            ModelProviderDto result = providerService.updateProvider(internalRequest, request.getUserId());
            
            UpdateProviderResponse response = new UpdateProviderResponse();
            response.setStatus(Status.success());
            response.setId(result.getId());
            
            log.info("Provider updated successfully: id={}", result.getId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error updating provider: {}", e.getMessage());
            UpdateProviderResponse response = new UpdateProviderResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error updating provider", e);
            UpdateProviderResponse response = new UpdateProviderResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to update provider: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public DeleteProviderResponse deleteModelProvider(DeleteProviderRequest request) {
        try {
            log.info("Deleting model provider: id={}", request.getId());
            
            providerService.deleteProvider(request.getId());
            
            DeleteProviderResponse response = new DeleteProviderResponse();
            response.setStatus(Status.success());
            
            log.info("Provider deleted successfully: id={}", request.getId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error deleting provider: {}", e.getMessage());
            DeleteProviderResponse response = new DeleteProviderResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error deleting provider", e);
            DeleteProviderResponse response = new DeleteProviderResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to delete provider: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public CheckHealthResponse checkHealth(CheckHealthRequest request) {
        try {
            log.info("Checking health: checkDependencies={}", request.getCheckDependencies());
            
            boolean checkDeps = request.getCheckDependencies() != null ? request.getCheckDependencies() : false;
            HealthResponseDto health = healthService.checkHealth(checkDeps);
            
            List<ServiceHealthInfo> services = health.getServices().stream()
                .map(dto -> {
                    ServiceHealthInfo info = new ServiceHealthInfo();
                    info.setService(dto.getService());
                    info.setHealthy(dto.getHealthy());
                    info.setMessage(dto.getMessage());
                    info.setResponseTimeMs(dto.getResponseTimeMs());
                    return info;
                })
                .toList();
            
            CheckHealthResponse response = new CheckHealthResponse();
            response.setStatus(Status.success());
            response.setOverallHealthy(health.getOverallHealthy());
            response.setVersion(health.getVersion());
            response.setUptime(health.getUptime());
            response.setServices(services);
            
            log.info("Health check completed: healthy={}", health.getOverallHealthy());
            return response;
            
        } catch (Exception e) {
            log.error("Error checking health", e);
            CheckHealthResponse response = new CheckHealthResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to check health: " + e.getMessage()));
            response.setOverallHealthy(false);
            response.setServices(new ArrayList<>());
            return response;
        }
    }
    
    @Override
    public GetStatisticsResponse getStatistics(GetStatisticsRequest request) {
        try {
            log.info("Getting statistics: timeRange={}", request.getTimeRange());
            
            StatisticsDto stats = statisticsService.getStatistics(request.getTimeRange());
            
            GetStatisticsResponse response = new GetStatisticsResponse();
            response.setStatus(Status.success());
            response.setTotalUsers(stats.getTotalUsers());
            response.setTotalKnowledgeBases(stats.getTotalKnowledgeBases());
            response.setTotalFiles(stats.getTotalFiles());
            response.setTotalChats(stats.getTotalChats());
            response.setActiveTasks(stats.getActiveTasks());
            response.setServiceRequests(stats.getServiceRequests() != null ? 
                new HashMap<>(stats.getServiceRequests()) : new HashMap<>());
            response.setServiceAvgLatency(stats.getServiceAvgLatency() != null ? 
                new HashMap<>(stats.getServiceAvgLatency()) : new HashMap<>());
            
            log.info("Statistics retrieved successfully");
            return response;
            
        } catch (Exception e) {
            log.error("Error getting statistics", e);
            GetStatisticsResponse response = new GetStatisticsResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to get statistics: " + e.getMessage()));
            return response;
        }
    }
}
