package com.yuxi.mcp.repository;

import java.util.UUID;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.mcp.domain.MCPResource;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface MCPResourceRepository extends R2dbcRepository<MCPResource, UUID> {
    
    Mono<MCPResource> findByName(String name);
    
    Flux<MCPResource> findByResourceType(String resourceType);
    
    Flux<MCPResource> findByIsPublic(Boolean isPublic);
    
    Flux<MCPResource> findByCreatedBy(String createdBy);
    
    Flux<MCPResource> findByIsAvailable(Boolean isAvailable);
}
