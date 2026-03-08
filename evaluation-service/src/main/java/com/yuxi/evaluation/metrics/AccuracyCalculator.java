package com.yuxi.evaluation.metrics;

import java.util.Map;

import org.apache.commons.text.similarity.LevenshteinDistance;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.yuxi.evaluation.domain.MetricScore;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Accuracy Metric Calculator
 * Measures how accurate the output is compared to expected output
 * Uses Levenshtein distance for similarity calculation
 */
@Slf4j
@Component
public class AccuracyCalculator implements MetricCalculator {
    
    @Value("${evaluation.metrics.similarity.exact-match-threshold:0.95}")
    private double exactMatchThreshold;
    
    @Value("${evaluation.metrics.similarity.high-similarity-threshold:0.85}")
    private double highSimilarityThreshold;
    
    @Value("${evaluation.metrics.similarity.medium-similarity-threshold:0.70}")
    private double mediumSimilarityThreshold;
    
    private final LevenshteinDistance levenshtein = new LevenshteinDistance();
    
    @Override
    public Mono<MetricScore> calculate(String expected, String actual, Map<String, Object> context) {
        return Mono.fromCallable(() -> {
            if (expected == null || actual == null) {
                return MetricScore.builder()
                    .metricName(getMetricName())
                    .score(0.0)
                    .passed(false)
                    .feedback("Expected or actual output is null")
                    .build();
            }
            
            // Normalize strings
            String normalizedExpected = normalize(expected);
            String normalizedActual = normalize(actual);
            
            // Calculate similarity
            double similarity = calculateSimilarity(normalizedExpected, normalizedActual);
            
            // Determine if passed
            boolean passed = similarity >= mediumSimilarityThreshold;
            
            // Generate feedback
            String feedback = generateFeedback(similarity);
            
            MetricScore score = MetricScore.builder()
                .metricName(getMetricName())
                .score(similarity)
                .passed(passed)
                .feedback(feedback)
                .build();
            
            // Add details
            score.addDetail("expectedLength", expected.length());
            score.addDetail("actualLength", actual.length());
            score.addDetail("levenshteinDistance", levenshtein.apply(normalizedExpected, normalizedActual));
            score.addDetail("similarityPercentage", String.format("%.2f%%", similarity * 100));
            
            log.debug("Accuracy calculated: score={}, passed={}", similarity, passed);
            
            return score;
        }).subscribeOn(Schedulers.boundedElastic());
    }
    
    @Override
    public String getMetricName() {
        return "accuracy";
    }
    
    @Override
    public String getDescription() {
        return "Measures how accurate the output is compared to expected output using text similarity";
    }
    
    /**
     * Calculate similarity using Levenshtein distance
     */
    private double calculateSimilarity(String expected, String actual) {
        if (expected.equals(actual)) {
            return 1.0;
        }
        
        int maxLength = Math.max(expected.length(), actual.length());
        if (maxLength == 0) {
            return 1.0;
        }
        
        Integer distance = levenshtein.apply(expected, actual);
        if (distance == null) {
            distance = maxLength; // Max distance if computation exceeds threshold
        }
        
        return 1.0 - ((double) distance / maxLength);
    }
    
    /**
     * Normalize text for comparison
     */
    private String normalize(String text) {
        return text.toLowerCase()
            .trim()
            .replaceAll("\\s+", " ")
            .replaceAll("[^a-z0-9\\s]", "");
    }
    
    /**
     * Generate feedback based on similarity score
     */
    private String generateFeedback(double similarity) {
        if (similarity >= exactMatchThreshold) {
            return "Excellent! Output is nearly identical to expected output.";
        } else if (similarity >= highSimilarityThreshold) {
            return "Good! Output is highly similar to expected output with minor differences.";
        } else if (similarity >= mediumSimilarityThreshold) {
            return "Acceptable. Output has moderate similarity to expected output.";
        } else {
            return "Poor accuracy. Output significantly differs from expected output.";
        }
    }
}
