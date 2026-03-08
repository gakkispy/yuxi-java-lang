/*
 * @Date: 2026-02-02 13:57:44
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-09 14:51:58
 * @FilePath: /java/doc-processing-service/src/test/java/com/yuxi/docprocessing/parser/PDFParserTest.java
 */
package com.yuxi.docprocessing.parser;

import static org.assertj.core.api.Assertions.*;

import java.io.InputStream;

import org.junit.jupiter.api.Test;

import reactor.test.StepVerifier;

/**
 * PDF parser tests
 */
class PDFParserTest {
    
    private final PDFParser parser = new PDFParser();
    
    @Test
    void testSupportsMimeType() {
        assertThat(parser.supports("application/pdf")).isTrue();
        assertThat(parser.supports("application/json")).isFalse();
    }
    
    @Test
    void testParsePDF() {
        // Load test PDF from resources
        InputStream inputStream = getClass().getResourceAsStream("/test-documents/sample.pdf");
        if (inputStream == null) {
            System.out.println("Test PDF not found, skipping test");
            return;
        }
        
        StepVerifier.create(parser.parse(inputStream, "sample.pdf"))
            .assertNext(result -> {
                assertThat(result).isNotNull();
                assertThat(result.getText()).isNotEmpty();
                assertThat(result.getPageCount()).isGreaterThan(0);
                assertThat(result.getWordCount()).isGreaterThan(0);
            })
            .verifyComplete();
    }
}
