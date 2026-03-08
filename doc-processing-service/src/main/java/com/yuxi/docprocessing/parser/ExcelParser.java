package com.yuxi.docprocessing.parser;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.UUID;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.yuxi.docprocessing.domain.DocumentMetadata;
import com.yuxi.docprocessing.domain.ParsingResult;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Excel document parser using Apache POI
 */
@Slf4j
@Component
public class ExcelParser implements DocumentParser {
    
    @Value("${document.parsing.excel.max-rows:10000}")
    private int maxRows;
    
    private static final String[] SUPPORTED_MIME_TYPES = {
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",  // xlsx
        "application/vnd.ms-excel"  // xls
    };
    
    @Override
    public Mono<ParsingResult> parse(InputStream inputStream, String fileName) {
        return Mono.fromCallable(() -> {
            try (Workbook workbook = WorkbookFactory.create(inputStream)) {
                
                StringBuilder textBuilder = new StringBuilder();
                int totalRows = 0;
                
                // Process each sheet
                for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                    Sheet sheet = workbook.getSheetAt(i);
                    textBuilder.append("Sheet: ").append(sheet.getSheetName()).append("\n");
                    
                    int rowCount = 0;
                    for (Row row : sheet) {
                        if (rowCount++ >= maxRows) {
                            textBuilder.append("[... truncated ...]\n");
                            break;
                        }
                        
                        for (Cell cell : row) {
                            String cellValue = getCellValue(cell);
                            if (cellValue != null && !cellValue.isEmpty()) {
                                textBuilder.append(cellValue).append("\t");
                            }
                        }
                        textBuilder.append("\n");
                        totalRows++;
                    }
                    textBuilder.append("\n");
                }
                
                String text = textBuilder.toString();
                
                // Extract metadata
                DocumentMetadata metadata = extractMetadata(workbook);
                metadata.setPageCount(workbook.getNumberOfSheets());
                metadata.setLineCount(totalRows);
                
                // Build result
                ParsingResult result = ParsingResult.builder()
                    .text(text)
                    .pageCount(workbook.getNumberOfSheets())
                    .metadata(metadata)
                    .requiresOCR(false)
                    .build();
                
                result.calculateWordCount();
                
                log.info("Successfully parsed Excel: {}, sheets: {}, rows: {}", 
                    fileName, result.getPageCount(), totalRows);
                
                return result;
            } catch (Exception e) {
                log.error("Failed to parse Excel: {}", fileName, e);
                throw new RuntimeException("Excel parsing failed: " + e.getMessage(), e);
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
        return "ExcelParser";
    }
    
    private String getCellValue(Cell cell) {
        if (cell == null) {
            return "";
        }
        
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getDateCellValue().toString();
                }
                return String.valueOf(cell.getNumericCellValue());
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                return cell.getCellFormula();
            case BLANK:
                return "";
            default:
                return "";
        }
    }
    
    private DocumentMetadata extractMetadata(Workbook workbook) {
        try {
            return DocumentMetadata.builder()
                .metadataId(UUID.randomUUID())
                .title(workbook.getSpreadsheetVersion().toString())
                .createdAt(LocalDateTime.now())
                .build();
        } catch (Exception e) {
            log.warn("Failed to extract Excel metadata: {}", e.getMessage());
            return DocumentMetadata.builder()
                .metadataId(UUID.randomUUID())
                .createdAt(LocalDateTime.now())
                .build();
        }
    }
}
