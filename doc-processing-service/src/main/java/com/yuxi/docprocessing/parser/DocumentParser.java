package com.yuxi.docprocessing.parser;

import java.io.InputStream;

import com.yuxi.docprocessing.domain.ParsingResult;

import reactor.core.publisher.Mono;

/**
 * Document parser interface
 */
public interface DocumentParser {
    
    /**
     * Parse document from input stream
     */
    Mono<ParsingResult> parse(InputStream inputStream, String fileName);
    
    /**
     * Check if this parser supports the given MIME type
     */
    boolean supports(String mimeType);
    
    /**
     * Get supported MIME types
     */
    String[] getSupportedMimeTypes();
    
    /**
     * Get parser name
     */
    String getName();
}
