package com.yuxi.docprocessing.ocr;

import java.io.InputStream;

import com.yuxi.docprocessing.domain.OCRResult;

import reactor.core.publisher.Mono;

/**
 * OCR service interface
 */
public interface OCRService {
    
    /**
     * Perform OCR on image/document
     */
    Mono<OCRResult> performOCR(InputStream inputStream, String fileName);
    
    /**
     * Perform OCR with specific language
     */
    Mono<OCRResult> performOCR(InputStream inputStream, String fileName, String language);
    
    /**
     * Check if OCR is available
     */
    boolean isAvailable();
    
    /**
     * Get OCR engine name
     */
    String getName();
}
