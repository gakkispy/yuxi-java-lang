package com.yuxi.agentservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import lombok.Data;

/**
 * RAG 服务配置
 * 从 application.yml 的 rag.* 属性绑定配置
 *
 * @author Yuxi-Know
 * @since 1.0.0
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "rag")
public class RAGConfig {

    /**
     * 检索结果数量（Top-K）
     */
    private int topK = 20;

    /**
     * 是否启用重排序
     */
    private boolean rerankEnabled = true;

    /**
     * 最大上下文 token 数量
     */
    private int maxContextTokens = 4000;

    /**
     * 字符到 token 的平均比率（用于估算 token 数量）
     */
    private int charsPerToken = 4;

    /**
     * Milvus connection configuration
     */
    private MilvusConfig milvus = new MilvusConfig();

    /**
     * Milvus 配置类
     */
    @Data
    public static class MilvusConfig {
        /**
         * Milvus 服务地址
         */
        private String uri = "http://localhost:19530";

        /**
         * Milvus token（可选）
         */
        private String token = "";

        /**
         * Milvus 数据库名称
         */
        private String database = "yuxi_know";

        /**
         * 连接超时时间（毫秒）
         */
        private long connectTimeoutMs = 10000;
    }
}
