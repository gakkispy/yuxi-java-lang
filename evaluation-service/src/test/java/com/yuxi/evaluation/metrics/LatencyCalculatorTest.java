/*
 * @Date: 2026-02-02 14:07:06
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-09 14:53:11
 * @FilePath: /java/evaluation-service/src/test/java/com/yuxi/evaluation/metrics/LatencyCalculatorTest.java
 */
package com.yuxi.evaluation.metrics;

import static org.assertj.core.api.Assertions.*;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import reactor.test.StepVerifier;

/**
 * Latency Calculator Tests
 */
class LatencyCalculatorTest {
    
    private final LatencyCalculator calculator = new LatencyCalculator();
    
    @Test
    void testExcellentLatency() {
        Map<String, Object> context = new HashMap<>();
        context.put("executionTimeMs", 500L);
        
        StepVerifier.create(calculator.calculate("", "", context))
            .assertNext(score -> {
                assertThat(score.getScore()).isEqualTo(1.0);
                assertThat(score.getPassed()).isTrue();
                assertThat(score.getFeedback()).contains("Excellent");
            })
            .verifyComplete();
    }
    
    @Test
    void testGoodLatency() {
        Map<String, Object> context = new HashMap<>();
        context.put("executionTimeMs", 2000L);
        
        StepVerifier.create(calculator.calculate("", "", context))
            .assertNext(score -> {
                assertThat(score.getScore()).isGreaterThan(0.8);
                assertThat(score.getScore()).isLessThan(1.0);
                assertThat(score.getPassed()).isTrue();
            })
            .verifyComplete();
    }
    
    @Test
    void testSlowLatency() {
        Map<String, Object> context = new HashMap<>();
        context.put("executionTimeMs", 10000L);
        
        StepVerifier.create(calculator.calculate("", "", context))
            .assertNext(score -> {
                assertThat(score.getScore()).isLessThan(0.6);
                assertThat(score.getFeedback()).contains("Slow");
            })
            .verifyComplete();
    }
}
