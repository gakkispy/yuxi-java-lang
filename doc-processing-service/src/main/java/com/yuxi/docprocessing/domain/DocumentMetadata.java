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
 * Document Metadata Entity
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("document_metadata")
public class DocumentMetadata {
    
    @Id
    @Column("metadata_id")
    private UUID metadataId;
    
    @Column("job_id")
    private UUID jobId;
    
    // Document metadata
    @Column("title")
    private String title;
    
    @Column("author")
    private String author;
    
    @Column("subject")
    private String subject;
    
    @Column("keywords")
    private String keywords; // Array stored as String
    
    @Column("creator")
    private String creator;
    
    @Column("producer")
    private String producer;
    
    @Column("creation_date")
    private LocalDateTime creationDate;
    
    @Column("modification_date")
    private LocalDateTime modificationDate;
    
    // Content metadata
    @Column("page_count")
    private Integer pageCount;
    
    @Column("word_count")
    private Integer wordCount;
    
    @Column("character_count")
    private Integer characterCount;
    
    @Column("line_count")
    private Integer lineCount;
    
    @Column("paragraph_count")
    private Integer paragraphCount;
    
    // Image metadata
    @Column("width")
    private Integer width;
    
    @Column("height")
    private Integer height;
    
    @Column("color_space")
    private String colorSpace;
    
    @Column("has_alpha")
    private Boolean hasAlpha;
    
    // OCR metadata
    @Column("ocr_confidence")
    private Double ocrConfidence;
    
    @Column("ocr_language")
    private String ocrLanguage;
    
    // Custom fields
    @Column("custom_fields")
    private String customFields; // JSONB stored as String
    
    @Column("created_at")
    private LocalDateTime createdAt;
}
