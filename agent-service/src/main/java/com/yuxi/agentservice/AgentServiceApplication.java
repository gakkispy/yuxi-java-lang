package com.yuxi.agentservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Agent Service Application
 * Core service for AI agent orchestration using LangGraph4j + LangChain4j + Spring AI
 */
@SpringBootApplication(scanBasePackages = {"com.yuxi.agentservice", "com.yuxi.common"})
@EnableDiscoveryClient
@EnableAsync
public class AgentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgentServiceApplication.class, args);
    }
}
