package com.yuxi.integration.base;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.integration.IntegrationTestApplication;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Base class for all integration tests
 * Provides common setup and utilities
 */
@SpringBootTest(classes = IntegrationTestApplication.class)
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {
    
    @Value("${agent.service.url}")
    protected String agentServiceUrl;
    
    @Value("${doc.processing.service.url}")
    protected String docProcessingServiceUrl;
    
    @Value("${evaluation.service.url}")
    protected String evaluationServiceUrl;
    
    @Value("${mcp.service.url}")
    protected String mcpServiceUrl;
    
    @Value("${test.timeout.seconds}")
    protected int timeoutSeconds;
    
    @Autowired
    protected ObjectMapper objectMapper;
    
    protected WebClient agentClient;
    protected WebClient docProcessingClient;
    protected WebClient evaluationClient;
    protected WebClient mcpClient;
    
    @BeforeEach
    void setUpBaseTest() {
        agentClient = createWebClient(agentServiceUrl);
        docProcessingClient = createWebClient(docProcessingServiceUrl);
        evaluationClient = createWebClient(evaluationServiceUrl);
        mcpClient = createWebClient(mcpServiceUrl);
    }
    
    protected WebClient createWebClient(String baseUrl) {
        return WebClient.builder()
            .baseUrl(baseUrl)
            .defaultHeader("Content-Type", "application/json")
            .build();
    }
    
    protected Duration getTimeout() {
        return Duration.ofSeconds(timeoutSeconds);
    }
    
    /**
     * Wait for service to be ready
     */
    protected void waitForService(WebClient client, String healthEndpoint) {
        int maxRetries = 10;
        int retryDelay = 1000; // 1 second
        
        for (int i = 0; i < maxRetries; i++) {
            try {
                client.get()
                    .uri(healthEndpoint)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block(Duration.ofSeconds(5));
                return;
            } catch (Exception e) {
                if (i == maxRetries - 1) {
                    throw new RuntimeException("Service not ready after " + maxRetries + " attempts", e);
                }
                try {
                    Thread.sleep(retryDelay);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Interrupted while waiting for service", ie);
                }
            }
        }
    }
}
