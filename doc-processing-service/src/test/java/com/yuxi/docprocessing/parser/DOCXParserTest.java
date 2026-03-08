package com.yuxi.docprocessing.parser;

import static org.assertj.core.api.Assertions.*;

import java.io.InputStream;

import org.junit.jupiter.api.Test;

import reactor.test.StepVerifier;

/**
 * DOCX parser tests
 */
class DOCXParserTest {
    
    private final DOCXParser parser = new DOCXParser();
    
    @Test
    void testSupportsMimeType() {
        assertThat(parser.supports("application/vnd.openxmlformats-officedocument.wordprocessingml.document")).isTrue();
        assertThat(parser.supports("application/msword")).isTrue();
        assertThat(parser.supports("application/pdf")).isFalse();
    }
    
    @Test
    void testParseDOCX() {
        InputStream inputStream = getClass().getResourceAsStream("/test-documents/sample.docx");
        if (inputStream == null) {
            System.out.println("Test DOCX not found, skipping test");
            return;
        }
        
        StepVerifier.create(parser.parse(inputStream, "sample.docx"))
            .assertNext(result -> {
                assertThat(result).isNotNull();
                assertThat(result.getText()).isNotEmpty();
                assertThat(result.getWordCount()).isGreaterThan(0);
                assertThat(result.isRequiresOCR()).isFalse();
            })
            .verifyComplete();
    }
}
