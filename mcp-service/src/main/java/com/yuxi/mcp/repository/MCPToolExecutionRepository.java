package com.yuxi.mcp.repository;

import java.util.UUID;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.mcp.domain.MCPToolExecution;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface MCPToolExecutionRepository extends R2dbcRepository<MCPToolExecution, UUID> {
    
    Flux<MCPToolExecution> findByToolId(UUID toolId);
    
    Flux<MCPToolExecution> findBySessionId(String sessionId);
    
    Flux<MCPToolExecution> findByStatus(String status);
    
    Mono<Long> countByToolId(UUID toolId);
    
    Mono<Long> countByStatus(String status);
}
