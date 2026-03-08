package com.yuxi.docprocessing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Document Processing Service Application
 * 
 * Features:
 * - PDF, DOCX, Excel, Image parsing
 * - OCR for scanned documents
 * - Metadata extraction
 * - Integration with knowledge service
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableAsync
@EnableScheduling
public class DocProcessingServiceApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(DocProcessingServiceApplication.class, args);
    }
}
