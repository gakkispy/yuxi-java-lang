package com.yuxi.mcp.controller;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.mcp.domain.MCPResource;
import com.yuxi.mcp.repository.MCPResourceRepository;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Resource Controller
 * REST API for resource management
 */
@RestController
@RequestMapping("/api/v1/mcp/resources")
@RequiredArgsConstructor
public class ResourceController {
    
    private final MCPResourceRepository resourceRepository;
    
    /**
     * Create new resource
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<MCPResource> createResource(@RequestBody MCPResource resource) {
        resource.setCreatedAt(LocalDateTime.now());
        resource.setUpdatedAt(LocalDateTime.now());
        resource.setAccessCount(0L);
        
        if (resource.getIsAvailable() == null) {
            resource.setIsAvailable(true);
        }
        
        return resourceRepository.save(resource);
    }
    
    /**
     * Get resource by ID
     */
    @GetMapping("/{id}")
    public Mono<MCPResource> getResource(@PathVariable UUID id) {
        return resourceRepository.findById(id)
            .flatMap(resource -> {
                // Update access count
                resource.setAccessCount((resource.getAccessCount() != null ? resource.getAccessCount() : 0) + 1);
                resource.setLastAccessedAt(LocalDateTime.now());
                return resourceRepository.save(resource);
            });
    }
    
    /**
     * List resources
     */
    @GetMapping
    public Flux<MCPResource> listResources(
        @RequestParam(required = false) String resourceType,
        @RequestParam(required = false) Boolean isPublic
    ) {
        if (resourceType != null) {
            return resourceRepository.findByResourceType(resourceType);
        } else if (isPublic != null) {
            return resourceRepository.findByIsPublic(isPublic);
        }
        return resourceRepository.findAll();
    }
    
    /**
     * Update resource
     */
    @PutMapping("/{id}")
    public Mono<MCPResource> updateResource(
        @PathVariable UUID id,
        @RequestBody MCPResource updates
    ) {
        return resourceRepository.findById(id)
            .flatMap(existing -> {
                if (updates.getName() != null) existing.setName(updates.getName());
                if (updates.getResourceType() != null) existing.setResourceType(updates.getResourceType());
                if (updates.getUri() != null) existing.setUri(updates.getUri());
                if (updates.getContentType() != null) existing.setContentType(updates.getContentType());
                if (updates.getResourceData() != null) existing.setResourceData(updates.getResourceData());
                if (updates.getIsPublic() != null) existing.setIsPublic(updates.getIsPublic());
                if (updates.getIsAvailable() != null) existing.setIsAvailable(updates.getIsAvailable());
                
                existing.setUpdatedAt(LocalDateTime.now());
                
                return resourceRepository.save(existing);
            });
    }
    
    /**
     * Delete resource
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deleteResource(@PathVariable UUID id) {
        return resourceRepository.deleteById(id);
    }
}
