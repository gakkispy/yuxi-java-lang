package com.yuxi.docprocessing.parser;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.UUID;

import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;

import com.yuxi.docprocessing.domain.DocumentMetadata;
import com.yuxi.docprocessing.domain.ParsingResult;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * DOCX document parser using Apache POI
 */
@Slf4j
@Component
public class DOCXParser implements DocumentParser {
    
    private static final String[] SUPPORTED_MIME_TYPES = {
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/msword"
    };
    
    @Override
    public Mono<ParsingResult> parse(InputStream inputStream, String fileName) {
        return Mono.fromCallable(() -> {
            try (XWPFDocument document = new XWPFDocument(inputStream);
                 XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
                
                // Extract text
                String text = extractor.getText();
                
                // Extract metadata
                DocumentMetadata metadata = extractMetadata(document);
                
                // Build result
                ParsingResult result = ParsingResult.builder()
                    .text(text)
                    .pageCount(document.getProperties().getExtendedProperties().getPages())
                    .metadata(metadata)
                    .requiresOCR(false)
                    .build();
                
                result.calculateWordCount();
                
                log.info("Successfully parsed DOCX: {}, pages: {}, words: {}", 
                    fileName, result.getPageCount(), result.getWordCount());
                
                return result;
            } catch (Exception e) {
                log.error("Failed to parse DOCX: {}", fileName, e);
                throw new RuntimeException("DOCX parsing failed: " + e.getMessage(), e);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }
    
    @Override
    public boolean supports(String mimeType) {
        for (String supported : SUPPORTED_MIME_TYPES) {
            if (supported.equalsIgnoreCase(mimeType)) {
                return true;
            }
        }
        return false;
    }
    
    @Override
    public String[] getSupportedMimeTypes() {
        return SUPPORTED_MIME_TYPES;
    }
    
    @Override
    public String getName() {
        return "DOCXParser";
    }
    
    private DocumentMetadata extractMetadata(XWPFDocument document) {
        try {
            var coreProps = document.getProperties().getCoreProperties();
            var extProps = document.getProperties().getExtendedProperties();
            
            return DocumentMetadata.builder()
                .metadataId(UUID.randomUUID())
                .title(coreProps.getTitle())
                .author(coreProps.getCreator())
                .subject(coreProps.getSubject())
                .keywords(coreProps.getKeywords())
                .creator(coreProps.getCreator())
                .creationDate(coreProps.getCreated() != null ? 
                    LocalDateTime.ofInstant(coreProps.getCreated().toInstant(), 
                        java.time.ZoneId.systemDefault()) : null)
                .modificationDate(coreProps.getModified() != null ?
                    LocalDateTime.ofInstant(coreProps.getModified().toInstant(), 
                        java.time.ZoneId.systemDefault()) : null)
                .pageCount(extProps != null ? extProps.getPages() : null)
                .wordCount(extProps != null ? extProps.getCharacters() : null)
                .paragraphCount(extProps != null ? extProps.getParagraphs() : null)
                .lineCount(extProps != null ? extProps.getLines() : null)
                .createdAt(LocalDateTime.now())
                .build();
        } catch (Exception e) {
            log.warn("Failed to extract DOCX metadata: {}", e.getMessage());
            return DocumentMetadata.builder()
                .metadataId(UUID.randomUUID())
                .createdAt(LocalDateTime.now())
                .build();
        }
    }
}
