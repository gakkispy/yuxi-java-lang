package com.yuxi.agentservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import lombok.Data;

@Data
@Configuration
@ConfigurationProperties(prefix = "agent.chatbot")
public class ChatbotContextProperties {

    private String systemPrompt;
}
