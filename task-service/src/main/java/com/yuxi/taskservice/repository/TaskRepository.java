package com.yuxi.taskservice.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.yuxi.taskservice.entity.Task;

/**
 * Task Repository
 */
@Repository
public interface TaskRepository extends JpaRepository<Task, String> {
    
    List<Task> findByUserId(Integer userId);
    
    List<Task> findByStatus(String status);
    
    List<Task> findByTaskType(String taskType);

    List<Task> findByStatusIn(List<String> statuses);
    
    @Query("SELECT t FROM Task t WHERE " +
           "(:status IS NULL OR t.status = :status) " +
           "AND (:userId IS NULL OR t.userId = :userId) " +
           "AND (:taskType IS NULL OR t.taskType = :taskType) " +
           "ORDER BY t.priority DESC, t.createdAt DESC")
    Page<Task> searchTasks(@Param("status") String status,
                           @Param("userId") Integer userId,
                           @Param("taskType") String taskType,
                           Pageable pageable);

                @Query("SELECT t FROM Task t WHERE t.status = 'failed' " +
                    "AND (:taskType IS NULL OR t.taskType = :taskType) " +
                    "AND (:fromTime IS NULL OR t.createdAt >= :fromTime) " +
                    "ORDER BY t.createdAt DESC")
                Page<Task> searchFailedTasks(@Param("taskType") String taskType,
                                 @Param("fromTime") LocalDateTime fromTime,
                                 Pageable pageable);

                @Query("SELECT t FROM Task t WHERE t.status = 'failed' " +
                    "AND (:taskType IS NULL OR t.taskType = :taskType) " +
                    "AND (:fromTime IS NULL OR t.createdAt >= :fromTime) " +
                    "ORDER BY t.createdAt DESC")
                List<Task> findFailedTasksForReplay(@Param("taskType") String taskType,
                                     @Param("fromTime") LocalDateTime fromTime,
                                     Pageable pageable);

                @Query("SELECT t FROM Task t WHERE t.status = 'failed' ORDER BY t.createdAt DESC")
                Page<Task> searchFailedTasks(Pageable pageable);

                @Query("SELECT t FROM Task t WHERE t.status = 'failed' AND t.taskType = :taskType ORDER BY t.createdAt DESC")
                Page<Task> searchFailedTasksByType(@Param("taskType") String taskType, Pageable pageable);

                @Query("SELECT t FROM Task t WHERE t.status = 'failed' AND t.createdAt >= :fromTime ORDER BY t.createdAt DESC")
                Page<Task> searchFailedTasksSince(@Param("fromTime") LocalDateTime fromTime, Pageable pageable);

                @Query("SELECT t FROM Task t WHERE t.status = 'failed' AND t.taskType = :taskType AND t.createdAt >= :fromTime ORDER BY t.createdAt DESC")
                Page<Task> searchFailedTasksByTypeSince(@Param("taskType") String taskType,
                                                        @Param("fromTime") LocalDateTime fromTime,
                                                        Pageable pageable);

                @Query("SELECT t FROM Task t WHERE t.status = 'failed' ORDER BY t.createdAt DESC")
                List<Task> findFailedTasksForReplay(Pageable pageable);

                @Query("SELECT t FROM Task t WHERE t.status = 'failed' AND t.taskType = :taskType ORDER BY t.createdAt DESC")
                List<Task> findFailedTasksForReplayByType(@Param("taskType") String taskType, Pageable pageable);

                @Query("SELECT t FROM Task t WHERE t.status = 'failed' AND t.createdAt >= :fromTime ORDER BY t.createdAt DESC")
                List<Task> findFailedTasksForReplaySince(@Param("fromTime") LocalDateTime fromTime, Pageable pageable);

                @Query("SELECT t FROM Task t WHERE t.status = 'failed' AND t.taskType = :taskType AND t.createdAt >= :fromTime ORDER BY t.createdAt DESC")
                List<Task> findFailedTasksForReplayByTypeSince(@Param("taskType") String taskType,
                                                               @Param("fromTime") LocalDateTime fromTime,
                                                               Pageable pageable);
    
    long countByStatusAndUserId(String status, Integer userId);
    
    long countByStatus(String status);

    List<Task> findByStatusAndStartedAtBefore(String status, LocalDateTime before);

    @Query(value = "SELECT AVG(EXTRACT(EPOCH FROM (completed_at - started_at))) " +
            "FROM task_schema.tasks " +
            "WHERE status IN ('completed', 'failed', 'cancelled') " +
            "AND started_at IS NOT NULL AND completed_at IS NOT NULL",
            nativeQuery = true)
    Double findAverageDurationSeconds();
}
