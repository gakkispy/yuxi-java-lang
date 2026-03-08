package com.yuxi.mcp.repository;

import java.util.UUID;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.mcp.domain.MCPTool;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface MCPToolRepository extends R2dbcRepository<MCPTool, UUID> {
    
    Mono<MCPTool> findByName(String name);
    
    Flux<MCPTool> findByCategory(String category);
    
    Flux<MCPTool> findByEnabled(Boolean enabled);
    
    Flux<MCPTool> findByProvider(String provider);
    
    Flux<MCPTool> findByVerified(Boolean verified);
    
    Mono<Long> countByCategory(String category);
}
