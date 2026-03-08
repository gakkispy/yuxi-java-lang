/*
 * @Date: 2026-02-02 14:07:06
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-09 14:53:02
 * @FilePath: /java/evaluation-service/src/test/java/com/yuxi/evaluation/metrics/AccuracyCalculatorTest.java
 */
package com.yuxi.evaluation.metrics;

import static org.assertj.core.api.Assertions.*;

import java.util.HashMap;

import org.junit.jupiter.api.Test;

import reactor.test.StepVerifier;

/**
 * Accuracy Calculator Tests
 */
class AccuracyCalculatorTest {
    
    private final AccuracyCalculator calculator = new AccuracyCalculator();
    
    @Test
    void testExactMatch() {
        String text = "This is a test response";
        
        StepVerifier.create(calculator.calculate(text, text, new HashMap<>()))
            .assertNext(score -> {
                assertThat(score.getScore()).isEqualTo(1.0);
                assertThat(score.getPassed()).isTrue();
                assertThat(score.getMetricName()).isEqualTo("accuracy");
            })
            .verifyComplete();
    }
    
    @Test
    void testHighSimilarity() {
        String expected = "The quick brown fox jumps over the lazy dog";
        String actual = "The quick brown fox jumped over the lazy dog";
        
        StepVerifier.create(calculator.calculate(expected, actual, new HashMap<>()))
            .assertNext(score -> {
                assertThat(score.getScore()).isGreaterThan(0.85);
                assertThat(score.getPassed()).isTrue();
            })
            .verifyComplete();
    }
    
    @Test
    void testLowSimilarity() {
        String expected = "This is the expected output";
        String actual = "Completely different response";
        
        StepVerifier.create(calculator.calculate(expected, actual, new HashMap<>()))
            .assertNext(score -> {
                assertThat(score.getScore()).isLessThan(0.7);
                assertThat(score.getPassed()).isFalse();
            })
            .verifyComplete();
    }
}
