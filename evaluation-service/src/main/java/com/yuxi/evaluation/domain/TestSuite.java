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
 * Test Suite Entity - Collection of test cases
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("test_suites")
public class TestSuite {
    
    @Id
    @Column("test_suite_id")
    private UUID testSuiteId;
    
    @Column("name")
    private String name;
    
    @Column("description")
    private String description;
    
    // Configuration
    @Column("test_case_ids")
    private String testCaseIds; // UUID[] stored as String
    
    // Metadata
    @Column("category")
    private String category;
    
    @Column("tags")
    private String tags; // Array stored as String
    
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
}
