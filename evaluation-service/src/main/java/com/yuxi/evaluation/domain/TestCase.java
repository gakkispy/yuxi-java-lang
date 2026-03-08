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
 * Test Case Entity
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("test_cases")
public class TestCase {
    
    @Id
    @Column("test_case_id")
    private UUID testCaseId;
    
    @Column("name")
    private String name;
    
    @Column("description")
    private String description;
    
    // Input
    @Column("input_text")
    private String inputText;
    
    @Column("input_context")
    private String inputContext; // JSONB stored as String
    
    // Expected output
    @Column("expected_output")
    private String expectedOutput;
    
    @Column("expected_keywords")
    private String expectedKeywords; // Array stored as String
    
    // Agent configuration
    @Column("agent_id")
    private String agentId;
    
    @Column("agent_config")
    private String agentConfig; // JSONB stored as String
    
    // Metadata
    @Column("category")
    private String category;
    
    @Column("tags")
    private String tags; // Array stored as String
    
    @Column("difficulty")
    private Difficulty difficulty;
    
    @Column("priority")
    private Integer priority;
    
    // Timestamps
    @Column("created_by")
    private String createdBy;
    
    @Column("created_at")
    private LocalDateTime createdAt;
    
    @Column("updated_at")
    private LocalDateTime updatedAt;
    
    // Status
    @Column("enabled")
    private Boolean enabled;
    
    public enum Difficulty {
        EASY,
        MEDIUM,
        HARD
    }
}
