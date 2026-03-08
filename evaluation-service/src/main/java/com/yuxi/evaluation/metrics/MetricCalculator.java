package com.yuxi.evaluation.metrics;

import com.yuxi.evaluation.domain.MetricScore;

import reactor.core.publisher.Mono;

/**
 * Metric Calculator Interface
 * All metric calculators implement this interface
 */
public interface MetricCalculator {
    
    /**
     * Calculate metric score
     * 
     * @param expected Expected output
     * @param actual Actual output
     * @param context Additional context (input, metadata, etc.)
     * @return Metric score (0.0 - 1.0)
     */
    Mono<MetricScore> calculate(String expected, String actual, java.util.Map<String, Object> context);
    
    /**
     * Get metric name
     */
    String getMetricName();
    
    /**
     * Get metric description
     */
    String getDescription();
    
    /**
     * Check if metric is enabled
     */
    default boolean isEnabled() {
        return true;
    }
}
