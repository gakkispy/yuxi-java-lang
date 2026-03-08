package com.yuxi.docprocessing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.mock.web.MockMultipartFile;

import com.yuxi.docprocessing.domain.DocumentProcessingJob;
import com.yuxi.docprocessing.ocr.OCRService;
import com.yuxi.docprocessing.parser.ParserRegistry;
import com.yuxi.docprocessing.repository.DocumentProcessingJobRepository;

import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * Document processing service tests
 */
class DocumentProcessingServiceTest {
    
    @Mock
    private DocumentProcessingJobRepository jobRepository;
    
    @Mock
    private ParserRegistry parserRegistry;
    
    @Mock
    private OCRService ocrService;
    
    private DocumentProcessingService service;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new DocumentProcessingService(jobRepository, parserRegistry, ocrService);
    }
    
    @Test
    void testUploadDocument() {
        // Create mock file
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "test.pdf",
            "application/pdf",
            "test content".getBytes()
        );
        
        // Mock dependencies
        when(parserRegistry.isSupported("application/pdf")).thenReturn(true);
        when(jobRepository.save(any(DocumentProcessingJob.class)))
            .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        
        // Test upload
        StepVerifier.create(service.uploadDocument("user1", file, false, false, null))
            .assertNext(job -> {
                assertThat(job).isNotNull();
                assertThat(job.getUserId()).isEqualTo("user1");
                assertThat(job.getFileName()).isEqualTo("test.pdf");
                assertThat(job.getStatus()).isEqualTo(DocumentProcessingJob.JobStatus.PENDING);
            })
            .verifyComplete();
    }
}
