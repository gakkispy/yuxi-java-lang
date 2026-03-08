package com.yuxi.evaluation.metrics;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.yuxi.evaluation.domain.MetricScore;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Latency Metric Calculator
 * Measures response time performance
 */
@Slf4j
@Component
public class LatencyCalculator implements MetricCalculator {
    
    @Value("${evaluation.execution.timeout:60}")
    private long timeoutSeconds;
    
    // Latency thresholds in milliseconds
    private static final long EXCELLENT_LATENCY = 1000;   // < 1s
    private static final long GOOD_LATENCY = 3000;        // < 3s
    private static final long ACCEPTABLE_LATENCY = 5000;   // < 5s
    
    @Override
    public Mono<MetricScore> calculate(String expected, String actual, Map<String, Object> context) {
        return Mono.fromCallable(() -> {
            Long executionTimeMs = (Long) context.get("executionTimeMs");
            
            if (executionTimeMs == null) {
                return MetricScore.builder()
                    .metricName(getMetricName())
                    .score(0.5)
                    .passed(true)
                    .feedback("Execution time not available")
                    .build();
            }
            
            // Calculate score based on latency
            double score = calculateLatencyScore(executionTimeMs);
            boolean passed = executionTimeMs < (timeoutSeconds * 1000);
            String feedback = generateFeedback(executionTimeMs);
            
            MetricScore metricScore = MetricScore.builder()
                .metricName(getMetricName())
                .score(score)
                .passed(passed)
                .feedback(feedback)
                .build();
            
            metricScore.addDetail("executionTimeMs", executionTimeMs);
            metricScore.addDetail("executionTimeSec", executionTimeMs / 1000.0);
            metricScore.addDetail("timeoutSec", timeoutSeconds);
            
            log.debug("Latency calculated: {}ms, score={}, passed={}", 
                executionTimeMs, score, passed);
            
            return metricScore;
        }).subscribeOn(Schedulers.boundedElastic());
    }
    
    @Override
    public String getMetricName() {
        return "latency";
    }
    
    @Override
    public String getDescription() {
        return "Measures response time performance";
    }
    
    private double calculateLatencyScore(long latencyMs) {
        if (latencyMs <= EXCELLENT_LATENCY) {
            return 1.0;
        } else if (latencyMs <= GOOD_LATENCY) {
            // Linear interpolation between 1.0 and 0.8
            return 1.0 - 0.2 * (latencyMs - EXCELLENT_LATENCY) / (GOOD_LATENCY - EXCELLENT_LATENCY);
        } else if (latencyMs <= ACCEPTABLE_LATENCY) {
            // Linear interpolation between 0.8 and 0.6
            return 0.8 - 0.2 * (latencyMs - GOOD_LATENCY) / (ACCEPTABLE_LATENCY - GOOD_LATENCY);
        } else {
            // Exponential decay after acceptable threshold
            double excessTime = latencyMs - ACCEPTABLE_LATENCY;
            return Math.max(0.6 * Math.exp(-excessTime / 10000.0), 0.1);
        }
    }
    
    private String generateFeedback(long latencyMs) {
        if (latencyMs <= EXCELLENT_LATENCY) {
            return String.format("Excellent response time: %dms", latencyMs);
        } else if (latencyMs <= GOOD_LATENCY) {
            return String.format("Good response time: %dms (%.1fs)", latencyMs, latencyMs / 1000.0);
        } else if (latencyMs <= ACCEPTABLE_LATENCY) {
            return String.format("Acceptable response time: %dms (%.1fs)", latencyMs, latencyMs / 1000.0);
        } else {
            return String.format("Slow response time: %dms (%.1fs). Consider optimization.", 
                latencyMs, latencyMs / 1000.0);
        }
    }
}
