package com.yuxi.evaluation.repository;

import java.util.UUID;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.evaluation.domain.EvaluationResult;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface EvaluationResultRepository extends R2dbcRepository<EvaluationResult, UUID> {
    
    Mono<EvaluationResult> findByExecutionId(UUID executionId);
    
    Flux<EvaluationResult> findByPassed(Boolean passed);
    
    Flux<EvaluationResult> findByOverallScoreGreaterThan(Double score);
    
    Mono<Long> countByPassed(Boolean passed);
}
