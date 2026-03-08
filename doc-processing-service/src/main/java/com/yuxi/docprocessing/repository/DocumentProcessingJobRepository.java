package com.yuxi.docprocessing.repository;

import java.util.UUID;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.docprocessing.domain.DocumentProcessingJob;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Document processing job repository
 */
@Repository
public interface DocumentProcessingJobRepository extends R2dbcRepository<DocumentProcessingJob, UUID> {
    
    Flux<DocumentProcessingJob> findByUserId(String userId);
    
    Flux<DocumentProcessingJob> findByStatus(DocumentProcessingJob.JobStatus status);
    
    Flux<DocumentProcessingJob> findByUserIdAndStatus(String userId, DocumentProcessingJob.JobStatus status);
    
    Flux<DocumentProcessingJob> findByKnowledgeBaseId(String knowledgeBaseId);
    
    Mono<Long> countByStatus(DocumentProcessingJob.JobStatus status);
}
