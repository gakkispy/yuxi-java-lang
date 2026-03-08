package com.yuxi.chatservice.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Chat Message Entity
 */
@Entity
@Table(name = "chat_messages", schema = "chat_schema")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessage {
    
    @Id
    @Column(name = "message_id", length = 50)
    private String messageId;
    
    @Column(name = "session_id", nullable = false, length = 50)
    private String sessionId;
    
    @Column(nullable = false, length = 20)
    private String role; // "user", "assistant", "system"
    
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;
    
    @Column(columnDefinition = "TEXT")
    private String sources; // JSON array of source references
    
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
