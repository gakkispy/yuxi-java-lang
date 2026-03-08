package com.yuxi.evaluation.metrics;

import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.yuxi.evaluation.domain.MetricScore;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Coherence Metric Calculator
 * Measures the logical consistency and coherence of the output
 * Uses heuristics: sentence structure, transitions, repetition, etc.
 */
@Slf4j
@Component
public class CoherenceCalculator implements MetricCalculator {
    
    private static final Pattern SENTENCE_PATTERN = Pattern.compile("[.!?]+");
    private static final Pattern TRANSITION_WORDS = Pattern.compile(
        "\\b(however|therefore|furthermore|moreover|additionally|consequently|meanwhile|thus|hence)\\b",
        Pattern.CASE_INSENSITIVE
    );
    
    @Override
    public Mono<MetricScore> calculate(String expected, String actual, Map<String, Object> context) {
        return Mono.fromCallable(() -> {
            if (actual == null || actual.trim().isEmpty()) {
                return MetricScore.builder()
                    .metricName(getMetricName())
                    .score(0.0)
                    .passed(false)
                    .feedback("Output is empty")
                    .build();
            }
            
            double score = 0.0;
            StringBuilder feedbackBuilder = new StringBuilder();
            
            // 1. Sentence structure (30%)
            double sentenceScore = evaluateSentenceStructure(actual);
            score += sentenceScore * 0.3;
            feedbackBuilder.append(String.format("Sentence structure: %.2f. ", sentenceScore));
            
            // 2. Transition words (20%)
            double transitionScore = evaluateTransitions(actual);
            score += transitionScore * 0.2;
            feedbackBuilder.append(String.format("Transitions: %.2f. ", transitionScore));
            
            // 3. Repetition check (20%)
            double repetitionScore = evaluateRepetition(actual);
            score += repetitionScore * 0.2;
            feedbackBuilder.append(String.format("Repetition: %.2f. ", repetitionScore));
            
            // 4. Length appropriateness (15%)
            double lengthScore = evaluateLength(actual);
            score += lengthScore * 0.15;
            
            // 5. Paragraph structure (15%)
            double paragraphScore = evaluateParagraphs(actual);
            score += paragraphScore * 0.15;
            
            boolean passed = score >= 0.75;
            
            MetricScore metricScore = MetricScore.builder()
                .metricName(getMetricName())
                .score(score)
                .passed(passed)
                .feedback(feedbackBuilder.toString())
                .build();
            
            metricScore.addDetail("sentenceScore", sentenceScore);
            metricScore.addDetail("transitionScore", transitionScore);
            metricScore.addDetail("repetitionScore", repetitionScore);
            metricScore.addDetail("lengthScore", lengthScore);
            metricScore.addDetail("paragraphScore", paragraphScore);
            
            log.debug("Coherence calculated: score={}, passed={}", score, passed);
            
            return metricScore;
        }).subscribeOn(Schedulers.boundedElastic());
    }
    
    @Override
    public String getMetricName() {
        return "coherence";
    }
    
    @Override
    public String getDescription() {
        return "Measures the logical consistency and coherence of the output";
    }
    
    private double evaluateSentenceStructure(String text) {
        String[] sentences = SENTENCE_PATTERN.split(text);
        if (sentences.length == 0) return 0.5;
        
        int validSentences = 0;
        for (String sentence : sentences) {
            String trimmed = sentence.trim();
            // Check if sentence has reasonable length (5-200 words)
            int wordCount = trimmed.split("\\s+").length;
            if (wordCount >= 5 && wordCount <= 200) {
                validSentences++;
            }
        }
        
        return (double) validSentences / sentences.length;
    }
    
    private double evaluateTransitions(String text) {
        String[] sentences = SENTENCE_PATTERN.split(text);
        if (sentences.length <= 1) return 1.0; // Single sentence, no transitions needed
        
        int transitionsFound = 0;
        for (String sentence : sentences) {
            if (TRANSITION_WORDS.matcher(sentence).find()) {
                transitionsFound++;
            }
        }
        
        // Expect at least 20% of sentences to have transitions
        double transitionRatio = (double) transitionsFound / sentences.length;
        return Math.min(transitionRatio / 0.2, 1.0);
    }
    
    private double evaluateRepetition(String text) {
        String[] words = text.toLowerCase().split("\\s+");
        if (words.length < 10) return 1.0;
        
        // Count unique words
        long uniqueWords = java.util.Arrays.stream(words).distinct().count();
        double uniquenessRatio = (double) uniqueWords / words.length;
        
        // Expect at least 50% unique words
        return Math.min(uniquenessRatio / 0.5, 1.0);
    }
    
    private double evaluateLength(String text) {
        int wordCount = text.split("\\s+").length;
        
        // Ideal length: 20-500 words
        if (wordCount >= 20 && wordCount <= 500) {
            return 1.0;
        } else if (wordCount < 20) {
            return (double) wordCount / 20;
        } else {
            return Math.max(1.0 - (wordCount - 500) / 1000.0, 0.5);
        }
    }
    
    private double evaluateParagraphs(String text) {
        String[] paragraphs = text.split("\n\n+");
        if (paragraphs.length <= 1) return 0.7; // Single paragraph is okay
        
        // Multiple paragraphs with reasonable length
        int validParagraphs = 0;
        for (String para : paragraphs) {
            int wordCount = para.trim().split("\\s+").length;
            if (wordCount >= 10 && wordCount <= 300) {
                validParagraphs++;
            }
        }
        
        return (double) validParagraphs / paragraphs.length;
    }
}
