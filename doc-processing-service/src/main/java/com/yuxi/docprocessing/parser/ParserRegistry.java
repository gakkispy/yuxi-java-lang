package com.yuxi.docprocessing.parser;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * Document parser registry
 */
@Slf4j
@Component
public class ParserRegistry {
    
    private final Map<String, DocumentParser> parsers = new HashMap<>();
    
    public ParserRegistry(List<DocumentParser> parserList) {
        for (DocumentParser parser : parserList) {
            for (String mimeType : parser.getSupportedMimeTypes()) {
                parsers.put(mimeType.toLowerCase(), parser);
                log.info("Registered parser {} for MIME type: {}", 
                    parser.getName(), mimeType);
            }
        }
        log.info("Total parsers registered: {}", parserList.size());
    }
    
    /**
     * Get parser for MIME type
     */
    public Optional<DocumentParser> getParser(String mimeType) {
        return Optional.ofNullable(parsers.get(mimeType.toLowerCase()));
    }
    
    /**
     * Check if MIME type is supported
     */
    public boolean isSupported(String mimeType) {
        return parsers.containsKey(mimeType.toLowerCase());
    }
    
    /**
     * Get all registered parsers
     */
    public List<DocumentParser> getAllParsers() {
        return List.copyOf(parsers.values().stream().distinct().toList());
    }
}
