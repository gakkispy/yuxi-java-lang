package com.yuxi.evaluation.service;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.yuxi.evaluation.domain.TestCase;
import com.yuxi.evaluation.repository.TestCaseRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Test Case Management Service
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TestCaseService {
    
    private final TestCaseRepository testCaseRepository;
    
    public Mono<TestCase> createTestCase(TestCase testCase) {
        testCase.setTestCaseId(UUID.randomUUID());
        testCase.setCreatedAt(LocalDateTime.now());
        testCase.setEnabled(true);
        return testCaseRepository.save(testCase);
    }
    
    public Mono<TestCase> getTestCase(UUID id) {
        return testCaseRepository.findById(id);
    }
    
    public Flux<TestCase> getAllTestCases() {
        return testCaseRepository.findAll();
    }
    
    public Flux<TestCase> getTestCasesByCategory(String category) {
        return testCaseRepository.findByCategory(category);
    }
    
    public Mono<TestCase> updateTestCase(UUID id, TestCase testCase) {
        return testCaseRepository.findById(id)
            .flatMap(existing -> {
                existing.setName(testCase.getName());
                existing.setDescription(testCase.getDescription());
                existing.setInputText(testCase.getInputText());
                existing.setExpectedOutput(testCase.getExpectedOutput());
                existing.setUpdatedAt(LocalDateTime.now());
                return testCaseRepository.save(existing);
            });
    }
    
    public Mono<Void> deleteTestCase(UUID id) {
        return testCaseRepository.deleteById(id);
    }
}
