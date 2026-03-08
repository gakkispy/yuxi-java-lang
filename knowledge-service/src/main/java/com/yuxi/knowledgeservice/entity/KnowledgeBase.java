/*
 * @Date: 2026-02-02 11:18:15
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-03-02 15:09:14
 * @FilePath: /yuxi-java-lang/knowledge-service/src/main/java/com/yuxi/knowledgeservice/entity/KnowledgeBase.java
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
 * Knowledge Base Entity
 */
@Entity
@Table(name = "knowledge_bases", schema = "knowledge_schema")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeBase {
    
    @Id
    @Column(name = "db_id", length = 50)
    private String dbId;
    
    @Column(nullable = false, length = 200)
    private String name;
    
    @Column(length = 1000)
    private String description;
    
    @Column(name = "kb_type", nullable = false, length = 50)
    private String kbType; // milvus
    
    @Column(name = "user_id", nullable = false)
    private Integer userId;
    
    @Column(name = "file_count", nullable = false)
    private Integer fileCount = 0;

    @Column(name = "query_params", columnDefinition = "TEXT")
    private String queryParams;

    @Column(name = "sample_questions", columnDefinition = "TEXT")
    private String sampleQuestions;

    @Column(name = "share_config", columnDefinition = "TEXT")
    private String shareConfig;

    @Column(name = "additional_params", columnDefinition = "TEXT")
    private String additionalParams;
    
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
