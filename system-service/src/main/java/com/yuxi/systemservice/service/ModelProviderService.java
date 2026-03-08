package com.yuxi.systemservice.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.common.util.IdGenerator;
import com.yuxi.systemservice.dto.ModelProviderDto;
import com.yuxi.systemservice.dto.UpdateModelProviderRequest;
import com.yuxi.systemservice.entity.ModelProvider;
import com.yuxi.systemservice.repository.ModelProviderRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Model Provider Service
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ModelProviderService {
    
    private final ModelProviderRepository providerRepository;
    private final ObjectMapper objectMapper;
    private final EncryptionService encryptionService;
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    
    /**
     * List model providers by type
     */
    public List<ModelProviderDto> listProviders(String providerType) {
        List<ModelProvider> providers;
        
        if (providerType == null || providerType.isEmpty()) {
            providers = providerRepository.findAll();
        } else {
            providers = providerRepository.findByProviderType(providerType);
        }
        
        return providers.stream()
            .map(this::toDto)
            .collect(Collectors.toList());
    }
    
    /**
     * Get provider by ID
     */
    public ModelProviderDto getProvider(String id) {
        ModelProvider provider = providerRepository.findById(id)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Provider not found"));
        return toDto(provider);
    }
    
    /**
     * Create or update provider
     */
    @Transactional
    public ModelProviderDto updateProvider(UpdateModelProviderRequest request, Integer userId) {
        ModelProvider provider;
        
        if (request.getId() != null && !request.getId().isEmpty()) {
            // Update existing
            provider = providerRepository.findById(request.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Provider not found"));
        } else {
            // Create new
            provider = new ModelProvider();
            provider.setId(IdGenerator.uuid());
            provider.setCreatedBy(userId);
        }
        
        provider.setName(request.getName());
        provider.setProviderType(request.getProviderType());
        provider.setBaseUrl(request.getBaseUrl());
        // Only update API key if a non-masked value is supplied
        String newApiKey = request.getApiKey();
        if (newApiKey != null && !newApiKey.isBlank() && !newApiKey.startsWith("****")) {
            provider.setApiKey(encryptionService.encrypt(newApiKey));
        }
        provider.setIsActive(request.getIsActive() != null ? request.getIsActive() : true);
        
        // Convert models list to JSON
        try {
            provider.setModels(objectMapper.writeValueAsString(request.getModels()));
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to serialize models");
        }
        
        // Convert config map to JSON
        if (request.getConfig() != null) {
            try {
                provider.setConfig(objectMapper.writeValueAsString(request.getConfig()));
            } catch (Exception e) {
                throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to serialize config");
            }
        }
        
        provider = providerRepository.save(provider);
        log.info("Model provider saved: id={}, name={}, type={}", 
            provider.getId(), provider.getName(), provider.getProviderType());
        
        return toDto(provider);
    }
    
    /**
     * Delete provider
     */
    @Transactional
    public void deleteProvider(String id) {
        ModelProvider provider = providerRepository.findById(id)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Provider not found"));
        
        providerRepository.delete(provider);
        log.info("Model provider deleted: id={}, name={}", id, provider.getName());
    }
    
    /**
     * Get active providers by type
     */
    public List<ModelProviderDto> getActiveProviders(String providerType) {
        List<ModelProvider> providers;
        
        if (providerType != null && !providerType.isEmpty()) {
            providers = providerRepository.findByProviderTypeAndIsActiveTrue(providerType);
        } else {
            providers = providerRepository.findByIsActiveTrue();
        }
        
        return providers.stream()
            .map(this::toDto)
            .collect(Collectors.toList());
    }
    
    /**
     * Get the decrypted API key for a provider (for internal service use only).
     */
    public String getDecryptedApiKey(String id) {
        ModelProvider provider = providerRepository.findById(id)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Provider not found"));
        return encryptionService.decrypt(provider.getApiKey());
    }

    /**
     * Test provider connectivity by calling the OpenAI-compatible /models endpoint.
     * Returns a map with: success (boolean), message (String), latencyMs (long).
     */
    public Map<String, Object> testProviderConnection(String id) {
        ModelProvider provider = providerRepository.findById(id)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Provider not found"));

        String baseUrl = provider.getBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            return Map.of("success", false, "message", "Base URL is not configured", "latencyMs", 0L);
        }
        // Normalise base URL
        if (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }

        String decryptedKey = encryptionService.decrypt(provider.getApiKey());
        String testUrl = baseUrl + "/models";

        long start = System.currentTimeMillis();
        try {
            HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(testUrl))
                    .timeout(Duration.ofSeconds(15))
                    .GET();

            if (decryptedKey != null && !decryptedKey.isBlank()) {
                requestBuilder.header("Authorization", "Bearer " + decryptedKey);
            }

            HttpResponse<String> response = HTTP_CLIENT.send(
                    requestBuilder.build(), HttpResponse.BodyHandlers.ofString());
            long latency = System.currentTimeMillis() - start;

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                log.info("Provider test succeeded: id={}, status={}, latency={}ms",
                        id, response.statusCode(), latency);
                return Map.of("success", true, "message", "Connection successful", "latencyMs", latency);
            } else if (response.statusCode() == 401 || response.statusCode() == 403) {
                log.warn("Provider test auth failed: id={}, status={}", id, response.statusCode());
                return Map.of("success", false,
                        "message", "Authentication failed (HTTP " + response.statusCode() + ")",
                        "latencyMs", latency);
            } else {
                log.warn("Provider test returned non-2xx: id={}, status={}", id, response.statusCode());
                return Map.of("success", false,
                        "message", "Provider returned HTTP " + response.statusCode(),
                        "latencyMs", latency);
            }
        } catch (java.net.http.HttpTimeoutException e) {
            long latency = System.currentTimeMillis() - start;
            log.warn("Provider test timed out: id={}", id);
            return Map.of("success", false, "message", "Connection timed out after 15s", "latencyMs", latency);
        } catch (Exception e) {
            long latency = System.currentTimeMillis() - start;
            log.error("Provider test error: id={}, error={}", id, e.getMessage());
            return Map.of("success", false, "message", "Error: " + e.getMessage(), "latencyMs", latency);
        }
    }

    /**
     * Convert entity to DTO (mask API key)
     */
    private ModelProviderDto toDto(ModelProvider provider) {
        List<String> models = null;
        if (provider.getModels() != null) {
            try {
                models = objectMapper.readValue(provider.getModels(), new TypeReference<List<String>>() {});
            } catch (Exception e) {
                log.warn("Failed to parse models JSON for provider {}", provider.getId());
            }
        }
        
        Map<String, String> config = null;
        if (provider.getConfig() != null) {
            try {
                config = objectMapper.readValue(provider.getConfig(), new TypeReference<Map<String, String>>() {});
            } catch (Exception e) {
                log.warn("Failed to parse config JSON for provider {}", provider.getId());
                config = new HashMap<>();
            }
        }
        
        return ModelProviderDto.builder()
            .id(provider.getId())
            .name(provider.getName())
            .providerType(provider.getProviderType())
            .baseUrl(provider.getBaseUrl())
            .apiKey(maskApiKey(provider.getApiKey()))
            .models(models)
            .isActive(provider.getIsActive())
            .config(config)
            .createdAt(provider.getCreatedAt().format(FORMATTER))
            .build();
    }
    
    /**
     * Mask API key for security (show only last 4 characters)
     */
    private String maskApiKey(String apiKey) {
        if (apiKey == null || apiKey.length() <= 4) {
            return "****";
        }
        return "****" + apiKey.substring(apiKey.length() - 4);
    }
}
