package com.yuxi.docprocessing.parser;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Component;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.Directory;
import com.drew.metadata.Metadata;
import com.drew.metadata.Tag;
import com.yuxi.docprocessing.domain.DocumentMetadata;
import com.yuxi.docprocessing.domain.ParsingResult;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Image document parser
 * Extracts metadata from images
 * Returns empty text (requires OCR)
 */
@Slf4j
@Component
public class ImageParser implements DocumentParser {
    
    private static final String[] SUPPORTED_MIME_TYPES = {
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/gif",
        "image/bmp",
        "image/tiff",
        "image/webp"
    };
    
    @Override
    public Mono<ParsingResult> parse(InputStream inputStream, String fileName) {
        return Mono.fromCallable(() -> {
            try {
                // Mark input stream for reset
                InputStream stream = inputStream;
                if (!stream.markSupported()) {
                    stream = new java.io.BufferedInputStream(stream);
                }
                stream.mark(Integer.MAX_VALUE);
                
                // Read image
                BufferedImage image = ImageIO.read(stream);
                if (image == null) {
                    throw new RuntimeException("Failed to read image");
                }
                
                // Reset stream for metadata extraction
                inputStream.reset();
                
                // Extract metadata
                DocumentMetadata metadata = extractMetadata(inputStream, image);
                
                // Build result (no text, requires OCR)
                ParsingResult result = ParsingResult.builder()
                    .text("")
                    .pageCount(1)
                    .wordCount(0)
                    .metadata(metadata)
                    .requiresOCR(true)
                    .build();
                
                log.info("Successfully parsed image: {}, dimensions: {}x{}", 
                    fileName, image.getWidth(), image.getHeight());
                
                return result;
            } catch (Exception e) {
                log.error("Failed to parse image: {}", fileName, e);
                throw new RuntimeException("Image parsing failed: " + e.getMessage(), e);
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
        return "ImageParser";
    }
    
    private DocumentMetadata extractMetadata(InputStream inputStream, BufferedImage image) {
        DocumentMetadata.DocumentMetadataBuilder builder = DocumentMetadata.builder()
            .metadataId(UUID.randomUUID())
            .width(image.getWidth())
            .height(image.getHeight())
            .colorSpace(image.getColorModel().getColorSpace().getClass().getSimpleName())
            .hasAlpha(image.getColorModel().hasAlpha())
            .createdAt(LocalDateTime.now());
        
        try {
            // Extract EXIF and other metadata
            Metadata metadata = ImageMetadataReader.readMetadata(inputStream);
            
            for (Directory directory : metadata.getDirectories()) {
                for (Tag tag : directory.getTags()) {
                    String tagName = tag.getTagName();
                    String value = tag.getDescription();
                    
                    // Map common EXIF tags
                    switch (tagName) {
                        case "Image Description":
                            builder.title(value);
                            break;
                        case "Artist":
                            builder.author(value);
                            break;
                        case "Software":
                            builder.creator(value);
                            break;
                        case "Date/Time":
                            // Parse datetime if needed
                            break;
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to extract EXIF metadata: {}", e.getMessage());
        }
        
        return builder.build();
    }
}
