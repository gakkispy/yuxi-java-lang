package com.yuxi.evaluation.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.evaluation.domain.TestCase;
import com.yuxi.evaluation.domain.TestExecution;
import com.yuxi.evaluation.engine.EvaluationEngine;
import com.yuxi.evaluation.service.TestCaseService;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Test Case REST API
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/evaluation/testcases")
@RequiredArgsConstructor
public class TestCaseController {
    
    private final TestCaseService testCaseService;
    private final EvaluationEngine evaluationEngine;
    
    @PostMapping
    public Mono<TestCase> createTestCase(@RequestBody CreateTestCaseRequest request) {
        TestCase testCase = TestCase.builder()
            .name(request.getName())
            .description(request.getDescription())
            .inputText(request.getInputText())
            .expectedOutput(request.getExpectedOutput())
            .agentId(request.getAgentId())
            .category(request.getCategory())
            .difficulty(request.getDifficulty())
            .createdBy(request.getCreatedBy())
            .build();
        
        return testCaseService.createTestCase(testCase);
    }
    
    @GetMapping("/{id}")
    public Mono<TestCase> getTestCase(@PathVariable UUID id) {
        return testCaseService.getTestCase(id);
    }
    
    @GetMapping
    public Flux<TestCase> getAllTestCases(@RequestParam(required = false) String category) {
        if (category != null) {
            return testCaseService.getTestCasesByCategory(category);
        }
        return testCaseService.getAllTestCases();
    }
    
    @PutMapping("/{id}")
    public Mono<TestCase> updateTestCase(@PathVariable UUID id, @RequestBody TestCase testCase) {
        return testCaseService.updateTestCase(id, testCase);
    }
    
    @DeleteMapping("/{id}")
    public Mono<Void> deleteTestCase(@PathVariable UUID id) {
        return testCaseService.deleteTestCase(id);
    }
    
    @PostMapping("/{id}/execute")
    public Mono<TestExecution> executeTestCase(
            @PathVariable UUID id,
            @RequestHeader("x-user-id") String userId) {
        return evaluationEngine.executeTestCase(id, userId);
    }
    
    @PostMapping("/batch-execute")
    public Flux<TestExecution> batchExecute(
            @RequestBody BatchExecuteRequest request,
            @RequestHeader("x-user-id") String userId) {
        return evaluationEngine.executeTestSuite(request.getTestCaseIds(), userId);
    }
    
    @Data
    public static class CreateTestCaseRequest {
        private String name;
        private String description;
        private String inputText;
        private String expectedOutput;
        private String agentId;
        private String category;
        private TestCase.Difficulty difficulty;
        private String createdBy;
    }
    
    @Data
    public static class BatchExecuteRequest {
        private List<UUID> testCaseIds;
    }
}
