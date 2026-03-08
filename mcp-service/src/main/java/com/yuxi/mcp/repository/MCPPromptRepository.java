package com.yuxi.mcp.repository;

import java.util.UUID;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.mcp.domain.MCPPrompt;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface MCPPromptRepository extends R2dbcRepository<MCPPrompt, UUID> {
    
    Mono<MCPPrompt> findByName(String name);
    
    Flux<MCPPrompt> findByCategory(String category);
    
    Flux<MCPPrompt> findByIsActive(Boolean isActive);
    
    Mono<Long> countByCategory(String category);
}
