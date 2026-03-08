package com.yuxi.docprocessing.service;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.yuxi.docprocessing.domain.DocumentProcessingJob;
import com.yuxi.docprocessing.ocr.OCRService;
import com.yuxi.docprocessing.parser.DocumentParser;
import com.yuxi.docprocessing.parser.ParserRegistry;
import com.yuxi.docprocessing.repository.DocumentProcessingJobRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Document processing service
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentProcessingService {
    
    private final DocumentProcessingJobRepository jobRepository;
    private final ParserRegistry parserRegistry;
    private final OCRService ocrService;
    
    @Value("${document.storage.upload-dir:./uploads}")
    private String uploadDir;
    
    @Value("${document.storage.max-file-size:52428800}")
    private long maxFileSize;
    
    @Value("${document.ocr.enabled:true}")
    private boolean ocrEnabled;
    
    /**
     * Upload and process document
     */
    public Mono<DocumentProcessingJob> uploadDocument(
            String userId,
            MultipartFile file,
            Boolean enableOcr,
            Boolean extractImages,
            String knowledgeBaseId) {
        
        return Mono.fromCallable(() -> {
            // Validate file
            if (file.isEmpty()) {
                throw new RuntimeException("File is empty");
            }
            if (file.getSize() > maxFileSize) {
                throw new RuntimeException("File size exceeds maximum: " + maxFileSize);
            }
            
            // Check if MIME type is supported
            String mimeType = file.getContentType();
            if (!parserRegistry.isSupported(mimeType)) {
                throw new RuntimeException("Unsupported file type: " + mimeType);
            }
            
            // Create job
            UUID jobId = UUID.randomUUID();
            String fileName = file.getOriginalFilename();
            String storagePath = saveFile(file, jobId);
            
            DocumentProcessingJob job = DocumentProcessingJob.builder()
                .jobId(jobId)
                .userId(userId)
                .fileName(fileName)
                .fileSize(file.getSize())
                .mimeType(mimeType)
                .storagePath(storagePath)
                .status(DocumentProcessingJob.JobStatus.PENDING)
                .progress(0)
                .enableOcr(enableOcr != null ? enableOcr : false)
                .extractImages(extractImages != null ? extractImages : false)
                .extractMetadata(true)
                .knowledgeBaseId(knowledgeBaseId)
                .indexed(false)
                .createdAt(LocalDateTime.now())
                .build();
            
            return job;
        })
        .subscribeOn(Schedulers.boundedElastic())
        .flatMap(jobRepository::save)
        .doOnSuccess(job -> {
            log.info("Document uploaded: jobId={}, fileName={}, size={}", 
                job.getJobId(), job.getFileName(), job.getFileSize());
            // Trigger async processing
            processDocumentAsync(job.getJobId()).subscribe();
        });
    }
    
    /**
     * Get job status
     */
    public Mono<DocumentProcessingJob> getJobStatus(UUID jobId) {
        return jobRepository.findById(jobId)
            .switchIfEmpty(Mono.error(new RuntimeException("Job not found: " + jobId)));
    }
    
    /**
     * Get user's jobs
     */
    public Flux<DocumentProcessingJob> getUserJobs(String userId) {
        return jobRepository.findByUserId(userId);
    }
    
    /**
     * Get pending jobs
     */
    public Flux<DocumentProcessingJob> getPendingJobs() {
        return jobRepository.findByStatus(DocumentProcessingJob.JobStatus.PENDING);
    }
    
    /**
     * Delete job
     */
    public Mono<Void> deleteJob(UUID jobId) {
        return jobRepository.findById(jobId)
            .flatMap(job -> {
                // Delete file
                try {
                    Files.deleteIfExists(Path.of(job.getStoragePath()));
                } catch (IOException e) {
                    log.warn("Failed to delete file: {}", job.getStoragePath());
                }
                return jobRepository.delete(job);
            });
    }
    
    /**
     * Process document asynchronously
     */
    private Mono<Void> processDocumentAsync(UUID jobId) {
        return jobRepository.findById(jobId)
            .flatMap(job -> {
                // Update status to PROCESSING
                job.setStatus(DocumentProcessingJob.JobStatus.PROCESSING);
                job.setStartedAt(LocalDateTime.now());
                job.setProgress(10);
                return jobRepository.save(job);
            })
            .flatMap(job -> {
                try {
                    return processDocument(job);
                } catch (Exception e) {
                    log.error("Document processing failed: jobId={}", jobId, e);
                    return handleProcessingError(job, e);
                }
            })
            .subscribeOn(Schedulers.boundedElastic())
            .then();
    }
    
    /**
     * Process document
     */
    private Mono<DocumentProcessingJob> processDocument(DocumentProcessingJob job) {
        return Mono.fromCallable(() -> {
            // Get parser
            DocumentParser parser = parserRegistry.getParser(job.getMimeType())
                .orElseThrow(() -> new RuntimeException("No parser found for: " + job.getMimeType()));
            
            return parser;
        })
        .flatMap(parser -> {
            try (FileInputStream fis = new FileInputStream(job.getStoragePath())) {
                return parser.parse(fis, job.getFileName());
            } catch (Exception e) {
                return Mono.error(e);
            }
        })
        .flatMap(result -> {
            // Update job with parsing results
            job.setExtractedText(result.getText());
            job.setPageCount(result.getPageCount());
            job.setWordCount(result.getWordCount());
            job.setLanguage(result.getLanguage());
            job.setProgress(50);
            
            // Check if OCR is needed
            if (result.isRequiresOCR() && job.getEnableOcr() && ocrEnabled && ocrService.isAvailable()) {
                return performOCR(job);
            } else {
                return Mono.just(job);
            }
        })
        .flatMap(processedJob -> {
            // Mark as completed
            processedJob.setStatus(DocumentProcessingJob.JobStatus.COMPLETED);
            processedJob.setCompletedAt(LocalDateTime.now());
            processedJob.setProgress(100);
            return jobRepository.save(processedJob);
        })
        .doOnSuccess(completedJob -> {
            log.info("Document processing completed: jobId={}, fileName={}, wordCount={}", 
                completedJob.getJobId(), completedJob.getFileName(), completedJob.getWordCount());
        });
    }
    
    /**
     * Perform OCR on document
     */
    private Mono<DocumentProcessingJob> performOCR(DocumentProcessingJob job) {
        return Mono.fromCallable(() -> {
            try (FileInputStream fis = new FileInputStream(job.getStoragePath())) {
                return fis;
            }
        })
        .flatMap(fis -> ocrService.performOCR(fis, job.getFileName()))
        .map(ocrResult -> {
            // Update job with OCR results
            job.setExtractedText(ocrResult.getText());
            job.setLanguage(ocrResult.getLanguage());
            job.setProgress(80);
            
            // Recalculate word count
            if (ocrResult.getText() != null) {
                job.setWordCount(ocrResult.getText().split("\\s+").length);
            }
            
            return job;
        })
        .onErrorResume(e -> {
            log.error("OCR failed for job {}: {}", job.getJobId(), e.getMessage());
            // Continue without OCR
            return Mono.just(job);
        });
    }
    
    /**
     * Handle processing error
     */
    private Mono<DocumentProcessingJob> handleProcessingError(DocumentProcessingJob job, Throwable error) {
        job.setStatus(DocumentProcessingJob.JobStatus.FAILED);
        job.setErrorMessage(error.getMessage());
        job.setCompletedAt(LocalDateTime.now());
        return jobRepository.save(job);
    }
    
    /**
     * Save uploaded file
     */
    private String saveFile(MultipartFile file, UUID jobId) {
        try {
            Path uploadPath = Path.of(uploadDir);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }
            
            String fileName = jobId + "_" + file.getOriginalFilename();
            Path filePath = uploadPath.resolve(fileName);
            
            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
            
            return filePath.toString();
        } catch (IOException e) {
            throw new RuntimeException("Failed to save file: " + e.getMessage(), e);
        }
    }
}
