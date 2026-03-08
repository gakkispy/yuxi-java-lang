package com.yuxi.integration.docprocessing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.yuxi.integration.base.BaseIntegrationTest;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.web.reactive.function.BodyInserters;
import reactor.test.StepVerifier;

/**
 * Integration tests for Document Processing Service
 */
@DisplayName("Document Processing Service Integration Tests")
class DocumentProcessingServiceIT extends BaseIntegrationTest {
    
    @Test
    @DisplayName("Should upload and parse PDF document")
    void testPDFProcessing() {
        // Create multipart request
        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("file", new ClassPathResource("test-files/sample.pdf"));
        builder.part("userId", "test-user");
        
        StepVerifier.create(
            docProcessingClient.post()
                .uri("/api/v1/documents/upload")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(builder.build()))
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(Duration.ofSeconds(60))
        )
        .assertNext(response -> {
            assertThat(response).containsKey("jobId");
            assertThat(response.get("status")).isEqualTo("PENDING");
        })
        .verifyComplete();
    }
    
    @Test
    @DisplayName("Should parse DOCX document")
    void testDOCXProcessing() {
        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("file", new ClassPathResource("test-files/sample.docx"));
        builder.part("userId", "test-user");
        
        Map<String, Object> response = docProcessingClient.post()
            .uri("/api/v1/documents/upload")
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(builder.build()))
            .retrieve()
            .bodyToMono(Map.class)
            .block(Duration.ofSeconds(60));
        
        assertThat(response).isNotNull();
        String jobId = (String) response.get("jobId");
        
        // Wait for processing to complete
        await().atMost(Duration.ofSeconds(30))
            .pollInterval(Duration.ofSeconds(2))
            .until(() -> {
                Map<String, Object> status = docProcessingClient.get()
                    .uri("/api/v1/documents/jobs/{jobId}", jobId)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
                
                return "COMPLETED".equals(status.get("status"));
            });
        
        // Verify result
        Map<String, Object> job = docProcessingClient.get()
            .uri("/api/v1/documents/jobs/{jobId}", jobId)
            .retrieve()
            .bodyToMono(Map.class)
            .block();
        
        assertThat(job.get("status")).isEqualTo("COMPLETED");
        assertThat(job).containsKey("result");
    }
    
    @Test
    @DisplayName("Should perform OCR on image")
    void testOCRProcessing() {
        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("file", new ClassPathResource("test-files/sample-text.png"));
        builder.part("userId", "test-user");
        builder.part("enableOCR", "true");
        
        Map<String, Object> response = docProcessingClient.post()
            .uri("/api/v1/documents/upload")
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(builder.build()))
            .retrieve()
            .bodyToMono(Map.class)
            .block(Duration.ofSeconds(60));
        
        assertThat(response).isNotNull();
        String jobId = (String) response.get("jobId");
        
        // Wait for OCR to complete
        await().atMost(Duration.ofSeconds(60))
            .pollInterval(Duration.ofSeconds(3))
            .until(() -> {
                Map<String, Object> status = docProcessingClient.get()
                    .uri("/api/v1/documents/jobs/{jobId}", jobId)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
                
                return "COMPLETED".equals(status.get("status"));
            });
    }
    
    @Test
    @DisplayName("Should list processing jobs")
    void testListJobs() {
        StepVerifier.create(
            docProcessingClient.get()
                .uri("/api/v1/documents/jobs?userId=test-user")
                .retrieve()
                .bodyToFlux(Map.class)
                .timeout(getTimeout())
        )
        .expectNextCount(1)
        .thenCancel()
        .verify();
    }
    
    @Test
    @DisplayName("Should get job status")
    void testGetJobStatus() {
        // Create a job first
        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("file", new ClassPathResource("test-files/sample.pdf"));
        builder.part("userId", "test-user");
        
        Map<String, Object> response = docProcessingClient.post()
            .uri("/api/v1/documents/upload")
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(builder.build()))
            .retrieve()
            .bodyToMono(Map.class)
            .block(Duration.ofSeconds(60));
        
        String jobId = (String) response.get("jobId");
        
        StepVerifier.create(
            docProcessingClient.get()
                .uri("/api/v1/documents/jobs/{jobId}", jobId)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(getTimeout())
        )
        .assertNext(job -> {
            assertThat(job).containsKey("jobId");
            assertThat(job).containsKey("status");
            assertThat(job.get("jobId")).isEqualTo(jobId);
        })
        .verifyComplete();
    }
}
