package com.yuxi.docprocessing.parser;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Calendar;
import java.util.UUID;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import com.yuxi.docprocessing.domain.DocumentMetadata;
import com.yuxi.docprocessing.domain.ParsingResult;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * PDF document parser using Apache PDFBox
 */
@Slf4j
@Component
public class PDFParser implements DocumentParser {
    
    private static final String[] SUPPORTED_MIME_TYPES = {
        "application/pdf"
    };
    
    @Override
    public Mono<ParsingResult> parse(InputStream inputStream, String fileName) {
        return Mono.fromCallable(() -> {
            try (PDDocument document = Loader.loadPDF(new RandomAccessReadBuffer(inputStream))) {
                // Extract text
                PDFTextStripper stripper = new PDFTextStripper();
                // Enable sorting by position to improve text order
                stripper.setSortByPosition(true);
                String text = stripper.getText(document);
                
                // Extract metadata
                PDDocumentInformation info = document.getDocumentInformation();
                DocumentMetadata metadata = extractMetadata(info);
                
                int pageCount = document.getNumberOfPages();
                boolean isScanned = isScannedPDF(text, pageCount);
                // Build result
                ParsingResult result = ParsingResult.builder()
                    .text(text)
                    .pageCount(pageCount)
                    .metadata(metadata)
                    .requiresOCR(isScanned)
                    .build();
                
                result.calculateWordCount();
                
                log.info("Successfully parsed PDF: {}, pages: {}, words: {}", 
                    fileName, result.getPageCount(), result.getWordCount());
                
                return result;
            } catch (Exception e) {
                log.error("Failed to parse PDF: {}", fileName, e);
                throw new RuntimeException("PDF parsing failed: " + e.getMessage(), e);
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }
    
    @Override
    public boolean supports(String mimeType) {
        if (mimeType == null)  return false;
        for (String supported : SUPPORTED_MIME_TYPES) {
            if (supported.equalsIgnoreCase(mimeType)) return true;
        }
        return false;
    }
    
    @Override
    public String[] getSupportedMimeTypes() {
        return SUPPORTED_MIME_TYPES;
    }
    
    @Override
    public String getName() {
        return "PDFParser (基于 Apache PDFBox)";
    }
    
    private DocumentMetadata extractMetadata(PDDocumentInformation info) {
        // In case of info being null, return empty metadata
        if (info == null) {
            return DocumentMetadata.builder()
                .metadataId(UUID.randomUUID())
                .createdAt(LocalDateTime.now())
                .build();
        }
        return DocumentMetadata.builder()
            .metadataId(UUID.randomUUID())
            .title(info.getTitle())
            .author(info.getAuthor())
            .subject(info.getSubject())
            .keywords(info.getKeywords())
            .creator(info.getCreator())
            .producer(info.getProducer())
            .creationDate(toLocalDateTime(info.getCreationDate()))
            .modificationDate(toLocalDateTime(info.getModificationDate()))
            .createdAt(LocalDateTime.now())
            .build();
    }
    
    private LocalDateTime toLocalDateTime(Calendar calendar) {
        if (calendar == null) {
            return null;
        }
        try {
            return LocalDateTime.ofInstant(calendar.toInstant(), ZoneId.systemDefault());
        } catch (Exception e) {
            log.warn("Failed to convert PDF date, returning null", e);
            return null;
        }
    }
    
    /**
     * Heuristic to detect scanned PDFs
     * If text is very short relative to page count, likely scanned
     */
    private boolean isScannedPDF(String text, int pageCount) {
        if (text == null || text.trim().isEmpty()) {
            return true;
        }
        // If less than 50 characters per page, likely scanned
        double charsPerPage = (double) text.length() / pageCount;
        return charsPerPage < 50;
    }
}
