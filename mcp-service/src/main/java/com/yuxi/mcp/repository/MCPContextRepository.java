package com.yuxi.mcp.repository;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.mcp.domain.MCPContext;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface MCPContextRepository extends R2dbcRepository<MCPContext, UUID> {
    
    Flux<MCPContext> findBySessionId(String sessionId);
    
    Flux<MCPContext> findByContextType(String contextType);
    
    Flux<MCPContext> findByIsActive(Boolean isActive);
    
    Flux<MCPContext> findByExpiresAtBefore(LocalDateTime dateTime);
    
    Mono<Long> countBySessionId(String sessionId);
}
