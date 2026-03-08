package com.yuxi.docprocessing.domain;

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
 * Document Processing Job Entity
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("document_processing_jobs")
public class DocumentProcessingJob {
    
    @Id
    @Column("job_id")
    private UUID jobId;
    
    @Column("user_id")
    private String userId;
    
    @Column("file_name")
    private String fileName;
    
    @Column("file_size")
    private Long fileSize;
    
    @Column("mime_type")
    private String mimeType;
    
    @Column("storage_path")
    private String storagePath;
    
    @Column("status")
    private JobStatus status;
    
    @Column("error_message")
    private String errorMessage;
    
    @Column("progress")
    private Integer progress;
    
    // Processing options
    @Column("enable_ocr")
    private Boolean enableOcr;
    
    @Column("extract_images")
    private Boolean extractImages;
    
    @Column("extract_metadata")
    private Boolean extractMetadata;
    
    // Results
    @Column("extracted_text")
    private String extractedText;
    
    @Column("page_count")
    private Integer pageCount;
    
    @Column("word_count")
    private Integer wordCount;
    
    @Column("language")
    private String language;
    
    // Knowledge integration
    @Column("knowledge_base_id")
    private String knowledgeBaseId;
    
    @Column("indexed")
    private Boolean indexed;
    
    // Timestamps
    @Column("created_at")
    private LocalDateTime createdAt;
    
    @Column("started_at")
    private LocalDateTime startedAt;
    
    @Column("completed_at")
    private LocalDateTime completedAt;
    
    @Column("metadata")
    private String metadata; // JSONB stored as String
    
    public enum JobStatus {
        PENDING,
        PROCESSING,
        COMPLETED,
        FAILED
    }
}
