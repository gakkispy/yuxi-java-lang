package com.yuxi.evaluation;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Evaluation Service Application
 * 
 * Features:
 * - Test case and test suite management
 * - Automated evaluation execution
 * - Multiple metrics: accuracy, relevance, coherence, toxicity, latency
 * - LLM-based evaluation
 * - Report generation (HTML, JSON, CSV)
 * - Integration with agent-service
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableDubbo
@EnableAsync
@EnableScheduling
public class EvaluationServiceApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(EvaluationServiceApplication.class, args);
    }
}
