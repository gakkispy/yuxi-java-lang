package com.yuxi.taskservice.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Task Entity
 */
@Entity
@Table(name = "tasks", schema = "task_schema")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Task {
    
    @Id
    @Column(length = 50)
    private String id;
    
    @Column(name = "task_type", nullable = false, length = 50)
    private String taskType;
    
    @Column(nullable = false, length = 20)
    private String status; // pending, running, completed, failed, cancelled
    
    @Column(nullable = false)
    private Integer progress; // 0-100
    
    @Column(length = 500)
    private String message;
    
    @Column(columnDefinition = "TEXT")
    private String result; // JSON result data
    
    @Column(columnDefinition = "TEXT")
    private String error;
    
    @Column(columnDefinition = "TEXT")
    private String params; // JSON params
    
    @Column(name = "user_id", nullable = false)
    private Integer userId;
    
    @Column(nullable = false)
    private Integer priority; // 0-10

    @Column(name = "retry_count", nullable = false)
    private Integer retryCount; // number of retries attempted

    @Column(name = "max_retries", nullable = false)
    private Integer maxRetries; // max allowed retries

    @Column(name = "timeout_seconds")
    private Integer timeoutSeconds; // task-level timeout override (null = use global default)

    @Column(name = "cancel_requested")
    private Boolean cancelRequested; // cooperative cancellation flag

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (progress == null) progress = 0;
        if (status == null) status = "pending";
        if (retryCount == null) retryCount = 0;
        if (maxRetries == null) maxRetries = 3;
        if (cancelRequested == null) cancelRequested = false;
    }
}
