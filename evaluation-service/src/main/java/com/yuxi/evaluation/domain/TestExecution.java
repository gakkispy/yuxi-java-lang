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
 * Test Execution Entity - Records test execution details
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("test_executions")
public class TestExecution {
    
    @Id
    @Column("execution_id")
    private UUID executionId;
    
    @Column("test_case_id")
    private UUID testCaseId;
    
    @Column("test_suite_id")
    private UUID testSuiteId;
    
    // Execution details
    @Column("status")
    private ExecutionStatus status;
    
    // Input/Output
    @Column("actual_output")
    private String actualOutput;
    
    @Column("execution_time_ms")
    private Long executionTimeMs;
    
    // Error handling
    @Column("error_message")
    private String errorMessage;
    
    @Column("error_stack_trace")
    private String errorStackTrace;
    
    // Timestamps
    @Column("started_at")
    private LocalDateTime startedAt;
    
    @Column("completed_at")
    private LocalDateTime completedAt;
    
    @Column("created_at")
    private LocalDateTime createdAt;
    
    // Metadata
    @Column("executed_by")
    private String executedBy;
    
    @Column("execution_context")
    private String executionContext; // JSONB stored as String
    
    public enum ExecutionStatus {
        PENDING,
        RUNNING,
        COMPLETED,
        FAILED
    }
}
