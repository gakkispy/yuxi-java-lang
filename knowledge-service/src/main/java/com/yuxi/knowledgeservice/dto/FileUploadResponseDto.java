package com.yuxi.knowledgeservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * File Upload Response DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileUploadResponseDto {
    
    private String fileId;
    private String filePath;
    private Long fileSize;
    private String contentHash;
}
