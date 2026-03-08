package com.yuxi.evaluation.repository;

import java.util.UUID;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.evaluation.domain.TestExecution;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface TestExecutionRepository extends R2dbcRepository<TestExecution, UUID> {
    
    Flux<TestExecution> findByTestCaseId(UUID testCaseId);
    
    Flux<TestExecution> findByTestSuiteId(UUID testSuiteId);
    
    Flux<TestExecution> findByStatus(TestExecution.ExecutionStatus status);
    
    Flux<TestExecution> findByExecutedBy(String executedBy);
    
    Mono<Long> countByStatus(TestExecution.ExecutionStatus status);
}
