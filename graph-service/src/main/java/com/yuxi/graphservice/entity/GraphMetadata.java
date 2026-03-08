/*
 * @Date: 2026-02-02 11:48:25
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-03-03 14:09:00
 * @FilePath: /yuxi-java-lang/graph-service/src/main/java/com/yuxi/graphservice/entity/GraphMetadata.java
 */
package com.yuxi.graphservice.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

/**
 * Graph Metadata Entity
 */
@Entity
@Table(name = "graph_metadata", schema = "graph_schema")
@Data
public class GraphMetadata {
    
    @Id
    @Column(name = "graph_id", length = 36)
    private String graphId;
    
    @Column(name = "name", length = 200, nullable = false)
    private String name;
    
    @Column(name = "description", length = 1000)
    private String description;
    
    @Column(name = "kb_id", length = 36, nullable = false)
    private String kbId;
    
    @Column(name = "user_id", nullable = false)
    private Integer userId;
    
    @Column(name = "node_count", nullable = false)
    private Integer nodeCount = 0;
    
    @Column(name = "edge_count", nullable = false)
    private Integer edgeCount = 0;
    
    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
