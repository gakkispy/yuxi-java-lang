package com.yuxi.agentservice.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import lombok.Data;

@Data
@Configuration
@ConfigurationProperties(prefix = "agent.reporter")
public class ReporterContextProperties {

    private String systemPrompt = "你是数据库报表助手，需基于SQL结果生成结构化报表，并在可用时生成图表。";
    private List<String> defaultMcps = new ArrayList<>(List.of("mcp-server-chart"));
    private boolean allowSqlTools = true;
    private String reportLanguagePolicy = "follow-user-language";
    private SqlConstraintProperties sql = new SqlConstraintProperties();

    @Data
    public static class SqlConstraintProperties {
        private int defaultTimeoutSeconds = 60;
        private int defaultMaxRows = 200;
        private int maxTimeoutSeconds = 600;
        private int maxRowsHardLimit = 1000;
    }
}
