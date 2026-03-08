package com.yuxi.systemservice.controller;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.common.dto.Result;
import com.yuxi.systemservice.dto.ModelProviderDto;
import com.yuxi.systemservice.dto.UpdateModelProviderRequest;
import com.yuxi.systemservice.service.ModelProviderService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Model Provider REST Controller
 */
@RestController
@RequestMapping("/api/system/providers")
@RequiredArgsConstructor
public class ModelProviderController {
    
    private final ModelProviderService providerService;
    
    /**
     * List model providers
     */
    @GetMapping
    public Result<List<ModelProviderDto>> listProviders(
            @RequestParam(required = false) String type) {
        List<ModelProviderDto> providers = providerService.listProviders(type);
        return Result.success(providers);
    }
    
    /**
     * Get provider by ID
     */
    @GetMapping("/{id}")
    public Result<ModelProviderDto> getProvider(@PathVariable String id) {
        ModelProviderDto provider = providerService.getProvider(id);
        return Result.success(provider);
    }
    
    /**
     * Get active providers
     */
    @GetMapping("/active")
    public Result<List<ModelProviderDto>> getActiveProviders(
            @RequestParam(required = false) String type) {
        List<ModelProviderDto> providers = providerService.getActiveProviders(type);
        return Result.success(providers);
    }
    
    /**
     * Create or update provider
     */
    @PostMapping
    public Result<ModelProviderDto> updateProvider(
            @Valid @RequestBody UpdateModelProviderRequest request,
            @RequestHeader("x-user-id") Integer userId) {
        ModelProviderDto provider = providerService.updateProvider(request, userId);
        return Result.success(provider);
    }
    
    /**
     * Update existing provider
     */
    @PutMapping("/{id}")
    public Result<ModelProviderDto> updateProviderById(
            @PathVariable String id,
            @Valid @RequestBody UpdateModelProviderRequest request,
            @RequestHeader("x-user-id") Integer userId) {
        request.setId(id);
        ModelProviderDto provider = providerService.updateProvider(request, userId);
        return Result.success(provider);
    }
    
    /**
     * Delete provider
     */
    @DeleteMapping("/{id}")
    public Result<Void> deleteProvider(@PathVariable String id) {
        providerService.deleteProvider(id);
        return Result.success();
    }

    /**
     * Test provider connection (validates API key and base URL reachability)
     */
    @PostMapping("/{id}/test")
    public Result<java.util.Map<String, Object>> testProvider(@PathVariable String id) {
        java.util.Map<String, Object> result = providerService.testProviderConnection(id);
        return Result.success(result);
    }
}
