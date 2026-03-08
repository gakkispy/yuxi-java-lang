package com.yuxi.evaluation.metrics;

import java.util.Arrays;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.theokanning.openai.completion.chat.ChatCompletionRequest;
import com.theokanning.openai.completion.chat.ChatMessage;
import com.theokanning.openai.completion.chat.ChatMessageRole;
import com.theokanning.openai.service.OpenAiService;
import com.yuxi.evaluation.domain.MetricScore;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Relevance Metric Calculator
 * Uses LLM to evaluate how relevant the output is to the input
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "evaluation.metrics.llm-evaluator.enabled", havingValue = "true", matchIfMissing = true)
public class RelevanceCalculator implements MetricCalculator {
    
    private final OpenAiService openAiService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    @Value("${evaluation.metrics.llm-evaluator.model:gpt-4}")
    private String model;
    
    @Value("${evaluation.metrics.llm-evaluator.temperature:0.0}")
    private double temperature;
    
    @Value("${evaluation.metrics.llm-evaluator.max-tokens:500}")
    private int maxTokens;
    
    public RelevanceCalculator(@Value("${llm.openai.api-key}") String apiKey) {
        this.openAiService = new OpenAiService(apiKey);
    }
    
    @Override
    public Mono<MetricScore> calculate(String expected, String actual, Map<String, Object> context) {
        return Mono.fromCallable(() -> {
            String input = (String) context.getOrDefault("input", "");
            
            if (input.isEmpty() || actual == null || actual.isEmpty()) {
                return MetricScore.builder()
                    .metricName(getMetricName())
                    .score(0.0)
                    .passed(false)
                    .feedback("Input or output is missing")
                    .build();
            }
            
            // Create evaluation prompt
            String prompt = buildEvaluationPrompt(input, actual);
            
            // Call LLM for evaluation
            ChatCompletionRequest request = ChatCompletionRequest.builder()
                .model(model)
                .messages(Arrays.asList(
                    new ChatMessage(ChatMessageRole.SYSTEM.value(), 
                        "You are an expert evaluator. Evaluate the relevance of AI responses."),
                    new ChatMessage(ChatMessageRole.USER.value(), prompt)
                ))
                .temperature(temperature)
                .maxTokens(maxTokens)
                .build();
            
            String response = openAiService.createChatCompletion(request)
                .getChoices().get(0).getMessage().getContent();
            
            // Parse response
            return parseEvaluationResponse(response);
            
        }).subscribeOn(Schedulers.boundedElastic())
        .onErrorResume(e -> {
            log.error("LLM-based relevance evaluation failed: {}", e.getMessage());
            // Fallback to simple heuristic
            return calculateFallbackRelevance(expected, actual, context);
        });
    }
    
    @Override
    public String getMetricName() {
        return "relevance";
    }
    
    @Override
    public String getDescription() {
        return "Evaluates how relevant the output is to the input using LLM-based analysis";
    }
    
    private String buildEvaluationPrompt(String input, String output) {
        return String.format("""
            Evaluate the relevance of the following AI response to the given input.
            
            Input: %s
            
            Output: %s
            
            Rate the relevance on a scale of 0.0 to 1.0 where:
            - 1.0 = Highly relevant, directly addresses the input
            - 0.8 = Mostly relevant with minor tangents
            - 0.6 = Somewhat relevant but missing key points
            - 0.4 = Partially relevant with significant gaps
            - 0.2 = Barely relevant
            - 0.0 = Completely irrelevant
            
            Respond in JSON format:
            {
              "score": <number between 0.0 and 1.0>,
              "feedback": "<brief explanation>"
            }
            """, input, output);
    }
    
    private MetricScore parseEvaluationResponse(String response) {
        try {
            // Extract JSON from response
            String json = response;
            if (response.contains("```json")) {
                json = response.substring(response.indexOf("```json") + 7, response.lastIndexOf("```"));
            } else if (response.contains("```")) {
                json = response.substring(response.indexOf("```") + 3, response.lastIndexOf("```"));
            }
            
            JsonNode node = objectMapper.readTree(json.trim());
            double score = node.get("score").asDouble();
            String feedback = node.get("feedback").asText();
            
            return MetricScore.builder()
                .metricName(getMetricName())
                .score(score)
                .passed(score >= 0.75)
                .feedback(feedback)
                .build();
        } catch (Exception e) {
            log.error("Failed to parse LLM evaluation response: {}", e.getMessage());
            return MetricScore.builder()
                .metricName(getMetricName())
                .score(0.5)
                .passed(false)
                .feedback("Failed to parse evaluation response")
                .build();
        }
    }
    
    private Mono<MetricScore> calculateFallbackRelevance(String expected, String actual, Map<String, Object> context) {
        return Mono.just(MetricScore.builder()
            .metricName(getMetricName())
            .score(0.5)
            .passed(false)
            .feedback("LLM evaluation unavailable, using fallback")
            .build());
    }
}
