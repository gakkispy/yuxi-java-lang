package com.yuxi.evaluation.repository;

import java.util.UUID;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.evaluation.domain.TestCase;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface TestCaseRepository extends R2dbcRepository<TestCase, UUID> {
    
    Flux<TestCase> findByCategory(String category);
    
    Flux<TestCase> findByCreatedBy(String createdBy);
    
    Flux<TestCase> findByEnabled(Boolean enabled);
    
    Flux<TestCase> findByAgentId(String agentId);
    
    Mono<Long> countByCategory(String category);
}
