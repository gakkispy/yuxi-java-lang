package com.yuxi.knowledgeservice.controller;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.dto.Result;
import com.yuxi.knowledgeservice.dto.FileInfoDto;
import com.yuxi.knowledgeservice.dto.FileUploadResponseDto;
import com.yuxi.knowledgeservice.dto.ProcessDocumentRequest;
import com.yuxi.knowledgeservice.service.DocumentFileService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Document File REST Controller
 */
@RestController
@RequestMapping("/api/knowledge/files")
@RequiredArgsConstructor
public class DocumentFileController {
    
    private final DocumentFileService documentFileService;
    
    /**
     * Upload file
     */
    @PostMapping("/upload")
    public Result<FileUploadResponseDto> uploadFile(
            @RequestHeader("x-user-id") Integer userId,
            @RequestParam String dbId,
            @RequestParam("file") MultipartFile file) {
        FileUploadResponseDto response = documentFileService.uploadFile(dbId, file, userId);
        return Result.success(response);
    }
    
    /**
     * List files
     */
    @GetMapping
    public Result<PageResponse<FileInfoDto>> listFiles(
            @RequestHeader("x-user-id") Integer userId,
            @RequestParam String dbId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String status) {
        
        PageRequest pageRequest = PageRequest.builder()
                .page(page)
                .pageSize(pageSize)
                .build();
            PageResponse<FileInfoDto> response = documentFileService.listFiles(dbId, pageRequest, status, userId);
        return Result.success(response);
    }
    
    /**
     * Get file info
     */
    @GetMapping("/{fileId}")
    public Result<FileInfoDto> getFile(
            @RequestHeader("x-user-id") Integer userId,
            @RequestParam String dbId,
            @PathVariable String fileId) {
        FileInfoDto file = documentFileService.getFile(dbId, fileId, userId);
        return Result.success(file);
    }
    
    /**
     * Delete file
     */
    @DeleteMapping("/{fileId}")
    public Result<Void> deleteFile(
            @RequestHeader("x-user-id") Integer userId,
            @RequestParam String dbId,
            @PathVariable String fileId) {
        documentFileService.deleteFile(dbId, fileId, userId);
        return Result.success();
    }
    
    /**
     * Process document
     */
    @PostMapping("/process")
    public Result<String> processDocument(
            @RequestHeader("x-user-id") Integer userId,
            @RequestParam String dbId,
            @Valid @RequestBody ProcessDocumentRequest request) {
        String taskId = documentFileService.processDocument(dbId, request, userId);
        return Result.success(taskId);
    }
}
