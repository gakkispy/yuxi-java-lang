package com.yuxi.knowledgeservice.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * File Info DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileInfoDto {
    
    private String fileId;
    private String fileName;
    private String filePath;
    private Long fileSize;
    private String contentType;
    private String status;
    private String parserType;
    private String errorMessage;
    private String markdownFilePath;
    private String parentId;
    private Boolean isFolder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
