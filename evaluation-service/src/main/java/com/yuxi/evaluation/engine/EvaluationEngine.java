package com.yuxi.evaluation.engine;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.yuxi.api.agent.AgentService;
import com.yuxi.api.agent.dto.ExecuteAgentSyncRequest;
import com.yuxi.api.agent.dto.ExecuteAgentSyncResponse;
import com.yuxi.evaluation.domain.EvaluationResult;
import com.yuxi.evaluation.domain.MetricScore;
import com.yuxi.evaluation.domain.TestCase;
import com.yuxi.evaluation.domain.TestExecution;
import com.yuxi.evaluation.metrics.MetricCalculator;
import com.yuxi.evaluation.repository.EvaluationResultRepository;
import com.yuxi.evaluation.repository.TestCaseRepository;
import com.yuxi.evaluation.repository.TestExecutionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Evaluation Engine - Executes tests and calculates metrics
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EvaluationEngine {
    
    private final TestCaseRepository testCaseRepository;
    private final TestExecutionRepository executionRepository;
    private final EvaluationResultRepository resultRepository;
    private final List<MetricCalculator> metricCalculators;

    @DubboReference
    private AgentService agentService;
    
    @Value("${evaluation.execution.timeout:60}")
    private long timeoutSeconds;
    
    /**
     * Execute single test case
     */
    public Mono<TestExecution> executeTestCase(UUID testCaseId, String executedBy) {
        return executeTestCase(testCaseId, executedBy, null);
    }

    /**
     * Execute single test case with execution context
     */
    public Mono<TestExecution> executeTestCase(UUID testCaseId, String executedBy, String executionContext) {
        return testCaseRepository.findById(testCaseId)
            .switchIfEmpty(Mono.error(new RuntimeException("Test case not found: " + testCaseId)))
            .flatMap(testCase -> {
                // Create execution record
                TestExecution execution = TestExecution.builder()
                    .executionId(UUID.randomUUID())
                    .testCaseId(testCaseId)
                    .status(TestExecution.ExecutionStatus.PENDING)
                    .executedBy(executedBy)
                    .executionContext(executionContext)
                    .createdAt(LocalDateTime.now())
                    .build();
                
                return executionRepository.save(execution)
                    .flatMap(savedExecution -> executeAndEvaluate(testCase, savedExecution));
            });
    }
    
    /**
     * Execute test suite
     */
    public Flux<TestExecution> executeTestSuite(List<UUID> testCaseIds, String executedBy) {
        return Flux.fromIterable(testCaseIds)
            .flatMap(testCaseId -> executeTestCase(testCaseId, executedBy));
    }
    
    /**
     * Execute and evaluate test case
     */
    private Mono<TestExecution> executeAndEvaluate(TestCase testCase, TestExecution execution) {
        // Update status to RUNNING
        execution.setStatus(TestExecution.ExecutionStatus.RUNNING);
        execution.setStartedAt(LocalDateTime.now());
        
        return executionRepository.save(execution)
            .flatMap(runningExecution -> {
                long startTime = System.currentTimeMillis();
                
                // Call agent service
                return callAgentService(testCase)
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .flatMap(actualOutput -> {
                        long executionTime = System.currentTimeMillis() - startTime;
                        
                        // Update execution with result
                        runningExecution.setActualOutput(actualOutput);
                        runningExecution.setExecutionTimeMs(executionTime);
                        runningExecution.setStatus(TestExecution.ExecutionStatus.COMPLETED);
                        runningExecution.setCompletedAt(LocalDateTime.now());
                        
                        return executionRepository.save(runningExecution)
                            .flatMap(completedExecution -> 
                                evaluateOutput(testCase, completedExecution)
                                    .thenReturn(completedExecution)
                            );
                    })
                    .onErrorResume(error -> {
                        // Handle execution error
                        runningExecution.setStatus(TestExecution.ExecutionStatus.FAILED);
                        runningExecution.setErrorMessage(error.getMessage());
                        runningExecution.setErrorStackTrace(Arrays.toString(error.getStackTrace()));
                        runningExecution.setCompletedAt(LocalDateTime.now());
                        
                        return executionRepository.save(runningExecution);
                    });
            });
    }
    
    /**
     * Call agent service to get output
     */
    private Mono<String> callAgentService(TestCase testCase) {
        return Mono.fromCallable(() -> {
            ExecuteAgentSyncRequest request = ExecuteAgentSyncRequest.builder()
                .agentId(testCase.getAgentId())
                .message(testCase.getInputText())
                .build();
            
            ExecuteAgentSyncResponse response = agentService.executeAgentSync(request);
            if (response.getStatus() != null && response.getStatus().getCode() != 200) {
                 throw new RuntimeException("Agent service error: " + response.getStatus().getMessage());
            }
            return response.getMessage();
        })
        .subscribeOn(Schedulers.boundedElastic())
        .onErrorResume(error -> {
            log.error("Agent service call failed: {}", error.getMessage());
            return Mono.error(error);
        });
    }
    
    /**
     * Evaluate output using all metrics
     */
    private Mono<EvaluationResult> evaluateOutput(TestCase testCase, TestExecution execution) {
        Map<String, Object> context = new HashMap<>();
        context.put("input", testCase.getInputText());
        context.put("executionTimeMs", execution.getExecutionTimeMs());
        
        // Calculate all metrics in parallel
        return Flux.fromIterable(metricCalculators)
            .filter(MetricCalculator::isEnabled)
            .flatMap(calculator -> 
                calculator.calculate(
                    testCase.getExpectedOutput(), 
                    execution.getActualOutput(), 
                    context
                )
                .onErrorResume(error -> {
                    log.error("Metric calculation failed for {}: {}", 
                        calculator.getMetricName(), error.getMessage());
                    return Mono.just(MetricScore.builder()
                        .metricName(calculator.getMetricName())
                        .score(0.0)
                        .passed(false)
                        .feedback("Calculation failed: " + error.getMessage())
                        .build());
                })
            )
            .collectList()
            .flatMap(metricScores -> {
                // Aggregate results
                EvaluationResult result = aggregateMetrics(execution.getExecutionId(), metricScores);
                return resultRepository.save(result);
            });
    }
    
    /**
     * Aggregate metric scores into evaluation result
     */
    private EvaluationResult aggregateMetrics(UUID executionId, List<MetricScore> metricScores) {
        double totalScore = 0.0;
        int passedCount = 0;
        
        EvaluationResult.EvaluationResultBuilder builder = EvaluationResult.builder()
            .resultId(UUID.randomUUID())
            .executionId(executionId);
        
        for (MetricScore score : metricScores) {
            totalScore += score.getScore();
            if (score.getPassed() != null && score.getPassed()) {
                passedCount++;
            }
            
            // Set individual scores
            switch (score.getMetricName()) {
                case "accuracy" -> builder.accuracyScore(score.getScore());
                case "relevance" -> builder.relevanceScore(score.getScore());
                case "coherence" -> builder.coherenceScore(score.getScore());
                case "toxicity" -> builder.toxicityScore(score.getScore());
                case "latency" -> builder.latencyScore(score.getScore());
            }
        }
        
        double overallScore = metricScores.isEmpty() ? 0.0 : totalScore / metricScores.size();
        boolean passed = passedCount == metricScores.size();
        
        return builder
            .overallScore(overallScore)
            .passed(passed)
            .feedback(generateFeedback(metricScores))
            .createdAt(LocalDateTime.now())
            .build();
    }
    
    /**
     * Generate feedback from metric scores
     */
    private String generateFeedback(List<MetricScore> metricScores) {
        StringBuilder feedback = new StringBuilder();
        
        for (MetricScore score : metricScores) {
            feedback.append(String.format("%s: %.2f - %s\n", 
                score.getMetricName(), 
                score.getScore(), 
                score.getFeedback()));
        }
        
        return feedback.toString();
    }
}
