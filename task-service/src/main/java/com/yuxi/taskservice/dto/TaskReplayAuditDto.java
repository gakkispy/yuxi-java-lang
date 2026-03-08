package com.yuxi.taskservice.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskReplayAuditDto {

    private String auditId;
    private String taskTypeFilter;
    private Integer hoursFilter;
    private Integer limitRequested;
    private Boolean dryRun;
    private Integer selectedCount;
    private Integer eligibleCount;
    private Integer skippedCount;
    private Integer succeededCount;
    private Integer failedCount;
    private Map<String, Integer> reasonSummary;
    private List<String> candidateTaskIds;
    private List<String> replayedTaskIds;
    private LocalDateTime createdAt;
}
