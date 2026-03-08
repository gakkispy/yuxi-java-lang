package com.yuxi.docprocessing.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.yuxi.docprocessing.controller.DocumentController.UploadResponse;
import com.yuxi.docprocessing.domain.DocumentProcessingJob;
import com.yuxi.docprocessing.service.DocumentProcessingService;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Document processing REST API
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/documents")
@RequiredArgsConstructor
public class DocumentController {
    
    private final DocumentProcessingService processingService;
    
    /**
     * Upload and process document
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<UploadResponse> uploadDocument(
            @RequestHeader("X-User-Id") String userId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) Boolean enableOcr,
            @RequestParam(required = false) Boolean extractImages,
            @RequestParam(required = false) String knowledgeBaseId) {
        
        return processingService.uploadDocument(userId, file, enableOcr, extractImages, knowledgeBaseId)
            .map(job -> new UploadResponse(
                job.getJobId(),
                job.getFileName(),
                job.getStatus().name(),
                "Document uploaded successfully. Processing started."))
            .onErrorResume(e -> {
                log.error("Upload failed: {}", e.getMessage());
                return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, e.getMessage()));
            });
    }
    
    /**
     * Get job status
     */
    @GetMapping("/{jobId}/status")
    public Mono<JobStatusResponse> getJobStatus(@PathVariable UUID jobId) {
        return processingService.getJobStatus(jobId)
            .map(this::toJobStatusResponse)
            .onErrorResume(e -> Mono.error(new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Job not found: " + jobId)));
    }
    
    /**
     * Get job result
     */
    @GetMapping("/{jobId}/result")
    public Mono<JobResultResponse> getJobResult(@PathVariable UUID jobId) {
        return processingService.getJobStatus(jobId)
            .map(job -> {
                if (job.getStatus() != DocumentProcessingJob.JobStatus.COMPLETED) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                        "Job not completed yet. Status: " + job.getStatus());
                }
                return toJobResultResponse(job);
            })
            .onErrorResume(e -> {
                if (e instanceof ResponseStatusException) {
                    return Mono.error(e);
                }
                return Mono.error(new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Job not found: " + jobId));
            });
    }
    
    /**
     * Get user's documents
     */
    @GetMapping
    public Flux<JobSummary> getUserDocuments(@RequestHeader("X-User-Id") String userId) {
        return processingService.getUserJobs(userId)
            .map(this::toJobSummary);
    }
    
    /**
     * Delete document
     */
    @DeleteMapping("/{jobId}")
    public Mono<DeleteResponse> deleteDocument(@PathVariable UUID jobId) {
        return processingService.deleteJob(jobId)
            .then(Mono.just(new DeleteResponse(jobId, "Document deleted successfully")))
            .onErrorResume(e -> Mono.error(new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Job not found: " + jobId)));
    }
    
    /**
     * Get pending jobs (admin only)
     */
    @GetMapping("/admin/pending")
    public Flux<JobSummary> getPendingJobs() {
        return processingService.getPendingJobs()
            .map(this::toJobSummary);
    }
    
    // Response DTOs
    
    @Data
    public static class UploadResponse {
        private final UUID jobId;
        private final String fileName;
        private final String status;
        private final String message;
    }
    
    @Data
    public static class JobStatusResponse {
        private final UUID jobId;
        private final String fileName;
        private final String status;
        private final Integer progress;
        private final String errorMessage;
        private final String createdAt;
        private final String startedAt;
        private final String completedAt;
    }
    
    @Data
    public static class JobResultResponse {
        private final UUID jobId;
        private final String fileName;
        private final String text;
        private final Integer pageCount;
        private final Integer wordCount;
        private final String language;
        private final String knowledgeBaseId;
        private final Boolean indexed;
    }
    
    @Data
    public static class JobSummary {
        private final UUID jobId;
        private final String fileName;
        private final Long fileSize;
        private final String mimeType;
        private final String status;
        private final Integer progress;
        private final String createdAt;
    }
    
    @Data
    public static class DeleteResponse {
        private final UUID jobId;
        private final String message;
    }
    
    // Mappers
    
    private JobStatusResponse toJobStatusResponse(DocumentProcessingJob job) {
        return new JobStatusResponse(
            job.getJobId(),
            job.getFileName(),
            job.getStatus().name(),
            job.getProgress(),
            job.getErrorMessage(),
            job.getCreatedAt() != null ? job.getCreatedAt().toString() : null,
            job.getStartedAt() != null ? job.getStartedAt().toString() : null,
            job.getCompletedAt() != null ? job.getCompletedAt().toString() : null
        );
    }
    
    private JobResultResponse toJobResultResponse(DocumentProcessingJob job) {
        return new JobResultResponse(
            job.getJobId(),
            job.getFileName(),
            job.getExtractedText(),
            job.getPageCount(),
            job.getWordCount(),
            job.getLanguage(),
            job.getKnowledgeBaseId(),
            job.getIndexed()
        );
    }
    
    private JobSummary toJobSummary(DocumentProcessingJob job) {
        return new JobSummary(
            job.getJobId(),
            job.getFileName(),
            job.getFileSize(),
            job.getMimeType(),
            job.getStatus().name(),
            job.getProgress(),
            job.getCreatedAt() != null ? job.getCreatedAt().toString() : null
        );
    }
}
