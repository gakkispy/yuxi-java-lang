package com.yuxi.evaluation.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.evaluation.controller.EvaluationController.EvaluationSummary;
import com.yuxi.evaluation.domain.EvaluationResult;
import com.yuxi.evaluation.domain.TestExecution;
import com.yuxi.evaluation.repository.EvaluationResultRepository;
import com.yuxi.evaluation.repository.TestExecutionRepository;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Evaluation Results REST API
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/evaluation/results")
@RequiredArgsConstructor
public class EvaluationController {
    
    private final TestExecutionRepository executionRepository;
    private final EvaluationResultRepository resultRepository;
    
    @GetMapping("/executions/{executionId}")
    public Mono<TestExecution> getExecution(@PathVariable UUID executionId) {
        return executionRepository.findById(executionId);
    }
    
    @GetMapping("/executions")
    public Flux<TestExecution> getAllExecutions(
            @RequestParam(required = false) TestExecution.ExecutionStatus status) {
        if (status != null) {
            return executionRepository.findByStatus(status);
        }
        return executionRepository.findAll();
    }
    
    @GetMapping("/{executionId}")
    public Mono<EvaluationResult> getResult(@PathVariable UUID executionId) {
        return resultRepository.findByExecutionId(executionId);
    }
    
    @GetMapping
    public Flux<EvaluationResult> getAllResults(
            @RequestParam(required = false) Boolean passed,
            @RequestParam(required = false) Double minScore) {
        if (passed != null) {
            return resultRepository.findByPassed(passed);
        }
        if (minScore != null) {
            return resultRepository.findByOverallScoreGreaterThan(minScore);
        }
        return resultRepository.findAll();
    }
    
    @GetMapping("/summary")
    public Mono<EvaluationSummary> getSummary() {
        return Mono.zip(
            resultRepository.count(),
            resultRepository.countByPassed(true),
            resultRepository.countByPassed(false)
        ).map(tuple -> new EvaluationSummary(
            tuple.getT1(),
            tuple.getT2(),
            tuple.getT3(),
            tuple.getT1() > 0 ? (double) tuple.getT2() / tuple.getT1() : 0.0
        ));
    }
    
    @Data
    public static class EvaluationSummary {
        private final Long totalTests;
        private final Long passedTests;
        private final Long failedTests;
        private final Double passRate;
    }
}
