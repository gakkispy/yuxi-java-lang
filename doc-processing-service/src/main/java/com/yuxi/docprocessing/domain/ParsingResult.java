package com.yuxi.docprocessing.domain;

import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Document parsing result
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ParsingResult {
    
    private String text;
    
    private Integer pageCount;
    
    private Integer wordCount;
    
    private String language;
    
    private DocumentMetadata metadata;
    
    private Map<String, Object> additionalData;
    
    private boolean requiresOCR;
    
    /**
     * Calculate word count from text
     */
    public void calculateWordCount() {
        if (text != null && !text.isEmpty()) {
            this.wordCount = text.split("\\s+").length;
        }
    }
}
