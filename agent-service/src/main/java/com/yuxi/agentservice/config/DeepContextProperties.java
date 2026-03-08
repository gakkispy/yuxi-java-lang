package com.yuxi.agentservice.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import lombok.Data;

@Data
@Configuration
@ConfigurationProperties(prefix = "agent.deep")
public class DeepContextProperties {

    private String systemPrompt = "你是一位专家级研究员，请先规划再研究并输出结构化结论。";
    private String subagentsModel = "openai/gpt-4o-mini";
    private int summaryTriggerTokens = 160000;
    private double summaryRetentionRatio = 0.6;
    private List<String> defaultSubAgents = new ArrayList<>(List.of("research", "evaluate"));
}
