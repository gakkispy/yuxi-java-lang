package com.yuxi.evaluation.domain;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Evaluation Result Entity - Stores metrics and scores
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("evaluation_results")
public class EvaluationResult {
    
    @Id
    @Column("result_id")
    private UUID resultId;
    
    @Column("execution_id")
    private UUID executionId;
    
    // Overall metrics
    @Column("passed")
    private Boolean passed;
    
    @Column("overall_score")
    private Double overallScore;
    
    // Individual metric scores (0.0 - 1.0)
    @Column("accuracy_score")
    private Double accuracyScore;
    
    @Column("relevance_score")
    private Double relevanceScore;
    
    @Column("coherence_score")
    private Double coherenceScore;
    
    @Column("toxicity_score")
    private Double toxicityScore;
    
    @Column("latency_score")
    private Double latencyScore;
    
    // Detailed analysis
    @Column("metric_details")
    private String metricDetails; // JSONB stored as String
    
    // Feedback
    @Column("feedback")
    private String feedback;
    
    @Column("suggestions")
    private String suggestions; // Array stored as String
    
    // Timestamps
    @Column("created_at")
    private LocalDateTime createdAt;
}
