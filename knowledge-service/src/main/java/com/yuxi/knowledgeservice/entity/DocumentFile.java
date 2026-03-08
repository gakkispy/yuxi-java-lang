/*
 * @Date: 2026-02-02 11:18:15
 * @LastEditors: gakkispy && yaosenjun@li


 * @LastEditTime: 2026-03-02 15:09:03
 * @FilePath: /yuxi-java-lang/
import jakarta.persistence.Id;knowledge-service/src/main/java/com/yuxi/knowledgeservice/entity/DocumentFile.java
 */
package com.yuxi.knowledgeservice.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Document File Entity
 */
@Entity
@Table(name = "document_files", schema = "knowledge_schema")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentFile {
    
    @Id
    @Column(name = "file_id", length = 50)
    private String fileId;
    
    @Column(name = "db_id", nullable = false, length = 50)
    private String dbId;
    
    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;
    
    @Column(name = "file_path", nullable = false, length = 500)
    private String filePath;
    
    @Column(name = "file_size", nullable = false)
    private Long fileSize;
    
    @Column(name = "content_type", length = 100)
    private String contentType;
    
    @Column(name = "content_hash", length = 64)
    private String contentHash;
    
    @Column(nullable = false, length = 20)
    private String status; // "pending", "processing", "completed", "failed"
    
    @Column(name = "parser_type", length = 50)
    private String parserType; // "default", "paddlex", "mineru", etc.
    
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "markdown_file_path", length = 500)
    private String markdownFilePath;

    @Column(name = "parent_id", length = 50)
    private String parentId;

    @Column(name = "is_folder", nullable = false)
    private Boolean isFolder = false;
    
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (status == null) {
            status = "pending";
        }
        if (isFolder == null) {
            isFolder = false;
        }
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
