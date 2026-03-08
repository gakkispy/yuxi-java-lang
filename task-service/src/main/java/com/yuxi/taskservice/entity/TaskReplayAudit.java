package com.yuxi.taskservice.entity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "task_replay_audits", schema = "task_schema")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskReplayAudit {

    @Id
    @Column(length = 50)
    private String id;

    @Column(name = "task_type_filter", length = 50)
    private String taskTypeFilter;

    @Column(name = "hours_filter")
    private Integer hoursFilter;

    @Column(name = "limit_requested", nullable = false)
    private Integer limitRequested;

    @Column(name = "dry_run", nullable = false)
    private Boolean dryRun;

    @Column(name = "selected_count", nullable = false)
    private Integer selectedCount;

    @Column(name = "eligible_count", nullable = false)
    private Integer eligibleCount;

    @Column(name = "skipped_count", nullable = false)
    private Integer skippedCount;

    @Column(name = "succeeded_count", nullable = false)
    private Integer succeededCount;

    @Column(name = "failed_count", nullable = false)
    private Integer failedCount;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "reason_summary", columnDefinition = "jsonb")
    private Map<String, Integer> reasonSummary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "candidate_task_ids", columnDefinition = "jsonb")
    private List<String> candidateTaskIds;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "replayed_task_ids", columnDefinition = "jsonb")
    private List<String> replayedTaskIds;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (dryRun == null) {
            dryRun = false;
        }
    }
}
