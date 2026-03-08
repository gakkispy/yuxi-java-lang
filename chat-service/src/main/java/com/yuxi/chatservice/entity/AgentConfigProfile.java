/*
 * @Date: 2026-02-28 09:26:14
 * @LastEditors: gakkispy && yaosenj

e.cn
 * @LastEditTime: 2026-03-06 09:15:00
 * @FilePath: /yuxi-java-lang/chat-service/src/main/java/com/yuxi/chatservice/entity/AgentConfigProfile.java
 */
package com.yuxi.chatservice.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

    /**
     * Agent config profile entity.
     */
    @Entity
    @Table(name = "agent_config_profiles", schema = "chat_schema")
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public class AgentConfigProfile {

        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        @Column(name = "id")
        private Long id;

        @Column(name = "user_id", nullable = false)
        private Integer userId;

        @Column(name = "agent_id", nullable = false, length = 100)
        private String agentId;

        @Column(name = "name", nullable = false, length = 100)
        private String name;

        @Column(name = "description", length = 500)
        private String description;

        @Column(name = "icon", length = 500)
        private String icon;

        @Column(name = "pics", columnDefinition = "TEXT")
        private String pics;

        @Column(name = "examples", columnDefinition = "TEXT")
        private String examples;

        @Column(name = "config_json", columnDefinition = "TEXT")
        private String configJson;

        @Column(name = "is_default", nullable = false)
        private Boolean isDefault = false;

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
