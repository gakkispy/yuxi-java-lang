package com.yuxi.docprocessing.domain;

import java.util.List;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * OCR result
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OCRResult {
    
    private String text;
    
    private Double confidence;
    
    private String language;
    
    private List<PageOCRResult> pages;
    
    private Map<String, Object> metadata;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PageOCRResult {
        
        private int pageNumber;
        
        private String text;
        
        private Double confidence;
        
        private List<WordOCRResult> words;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WordOCRResult {
        
        private String text;
        
        private Double confidence;
        
        private BoundingBox boundingBox;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BoundingBox {
        
        private int x;
        
        private int y;
        
        private int width;
        
        private int height;
    }
}
