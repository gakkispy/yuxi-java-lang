package com.yuxi.mcp.repository;

import java.util.UUID;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.mcp.domain.MCPSession;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface MCPSessionRepository extends R2dbcRepository<MCPSession, UUID> {
    
    Mono<MCPSession> findByClientId(String clientId);
    
    Flux<MCPSession> findByIsActive(Boolean isActive);
    
    Flux<MCPSession> findByConnectionType(String connectionType);
    
    Mono<Long> countByIsActive(Boolean isActive);
}
