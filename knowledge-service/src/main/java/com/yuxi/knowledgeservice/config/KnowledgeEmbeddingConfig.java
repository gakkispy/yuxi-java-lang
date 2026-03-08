package com.yuxi.knowledgeservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import lombok.Data;

@Data
@Configuration
@ConfigurationProperties(prefix = "knowledge.embedding")
public class KnowledgeEmbeddingConfig {

    private boolean enabled = false;
    private String apiUrl = "";
    private String apiKey = "";
    private String model = "";
    private long timeoutMs = 10000;
}
