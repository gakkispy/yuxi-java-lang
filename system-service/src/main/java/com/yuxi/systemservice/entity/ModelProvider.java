/*
 * @Date: 2026-02-02 11:08:58
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-05 15:37:58
 * @FilePath: /java/system-service/src/main/java/com/yuxi/systemservice/entity/ModelProvider.java
 */
package com.yuxi.systemservice.entity;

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
 * Model Provider Entity (LLM, Embedding, Rerank providers)
 */
@Entity
@Table(name = "model_providers", schema = "system_schema")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ModelProvider {
    
    @Id
    @Column(length = 50)
    private String id;
    
    @Column(nullable = false, length = 100)
    private String name;
    
    @Column(name = "provider_type", nullable = false, length = 20)
    private String providerType; // "llm", "embedding", "rerank"
    
    @Column(name = "base_url", nullable = false, length = 500)
    private String baseUrl;
    
    @Column(name = "api_key", nullable = false, length = 500)
    private String apiKey;
    
    @Column(columnDefinition = "TEXT")
    private String models; // JSON array of model names
    
    @Column(name = "is_active", nullable = false)
    private Boolean isActive;
    
    @Column(columnDefinition = "TEXT")
    private String config; // JSON for additional config
    
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @Column(name = "created_by")
    private Integer createdBy;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (isActive == null) {
            isActive = true;
        }
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
