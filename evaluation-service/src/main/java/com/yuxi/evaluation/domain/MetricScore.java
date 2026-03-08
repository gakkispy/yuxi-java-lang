package com.yuxi.evaluation.domain;

import java.util.HashMap;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Metric Score DTO - Used for metric calculation results
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricScore {
    
    private String metricName;
    
    private Double score; // 0.0 - 1.0
    
    private Boolean passed;
    
    private String feedback;
    
    @Builder.Default
    private Map<String, Object> details = new HashMap<>();
    
    public MetricScore(String metricName, Double score) {
        this.metricName = metricName;
        this.score = score;
    }
    
    public void addDetail(String key, Object value) {
        if (details == null) {
            details = new HashMap<>();
        }
        details.put(key, value);
    }
}
