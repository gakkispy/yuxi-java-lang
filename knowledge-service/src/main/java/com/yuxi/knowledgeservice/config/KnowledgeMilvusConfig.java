package com.yuxi.knowledgeservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import lombok.Data;

@Data
@Configuration
@ConfigurationProperties(prefix = "knowledge.milvus")
public class KnowledgeMilvusConfig {

    private boolean enabled = true;
    private String uri = "http://localhost:19530";
    private String token = "";
    private String database = "yuxi_know";
    private long connectTimeoutMs = 10000;
    private int embeddingDimension = 1024;
    private String indexType = "IVF_FLAT";
    private String metricType = "COSINE";
    private int indexNlist = 1024;
}