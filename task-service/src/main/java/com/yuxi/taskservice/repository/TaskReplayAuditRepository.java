package com.yuxi.taskservice.repository;

import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.taskservice.entity.TaskReplayAudit;

@Repository
public interface TaskReplayAuditRepository extends JpaRepository<TaskReplayAudit, String> {

    Page<TaskReplayAudit> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<TaskReplayAudit> findByTaskTypeFilterOrderByCreatedAtDesc(String taskTypeFilter, Pageable pageable);

    Page<TaskReplayAudit> findByCreatedAtGreaterThanEqualOrderByCreatedAtDesc(LocalDateTime createdAt, Pageable pageable);

    Page<TaskReplayAudit> findByTaskTypeFilterAndCreatedAtGreaterThanEqualOrderByCreatedAtDesc(
        String taskTypeFilter,
        LocalDateTime createdAt,
        Pageable pageable
    );

    Page<TaskReplayAudit> findByDryRunOrderByCreatedAtDesc(Boolean dryRun, Pageable pageable);

    Page<TaskReplayAudit> findByTaskTypeFilterAndDryRunOrderByCreatedAtDesc(
        String taskTypeFilter,
        Boolean dryRun,
        Pageable pageable
    );

    Page<TaskReplayAudit> findByCreatedAtGreaterThanEqualAndDryRunOrderByCreatedAtDesc(
        LocalDateTime createdAt,
        Boolean dryRun,
        Pageable pageable
    );

    Page<TaskReplayAudit> findByTaskTypeFilterAndCreatedAtGreaterThanEqualAndDryRunOrderByCreatedAtDesc(
        String taskTypeFilter,
        LocalDateTime createdAt,
        Boolean dryRun,
        Pageable pageable
    );
}
