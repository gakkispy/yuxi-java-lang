package com.yuxi.api.knowledge.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class FileInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String fileId;
    private String fileName;
    private String filePath;
    private Long fileSize;
    private String mimeType;
    private String status;
    private String error;
    private String createdAt;
    private String updatedAt;
}
