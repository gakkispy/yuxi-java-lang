package com.yuxi.knowledgeservice.controller;

import java.util.Map;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.dto.Result;
import com.yuxi.knowledgeservice.dto.CompatAddDocumentsRequest;
import com.yuxi.knowledgeservice.dto.CompatBatchDocumentRequest;
import com.yuxi.knowledgeservice.dto.FileInfoDto;
import com.yuxi.knowledgeservice.service.DocumentFileService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeDocumentCompatController {

    private final DocumentFileService documentFileService;

    @GetMapping("/databases/{dbId}/documents")
    public Result<PageResponse<FileInfoDto>> listDocumentsCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) String status) {
        PageRequest pageRequest = PageRequest.builder().page(page).pageSize(pageSize).build();
        return Result.success(documentFileService.listFiles(dbId, pageRequest, status, userId));
    }

    @PostMapping("/databases/{dbId}/documents")
    public Result<Map<String, Object>> addDocumentsCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @Valid @RequestBody CompatAddDocumentsRequest request) {
        Map<String, Object> result = documentFileService.addDocumentsCompat(dbId, request.getItems(), request.getParams(), userId);
        return Result.success(result);
    }

    @PostMapping("/databases/{dbId}/documents/parse")
    public Result<Map<String, Object>> parseDocumentsCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @Valid @RequestBody CompatBatchDocumentRequest request) {
        Map<String, Object> result = documentFileService.processDocumentsCompat(
            dbId,
            request.getFileIds(),
            request.getParams(),
            userId,
            "parse"
        );
        return Result.success(result);
    }

    @PostMapping("/databases/{dbId}/documents/index")
    public Result<Map<String, Object>> indexDocumentsCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @Valid @RequestBody CompatBatchDocumentRequest request) {
        Map<String, Object> result = documentFileService.processDocumentsCompat(
            dbId,
            request.getFileIds(),
            request.getParams(),
            userId,
            "index"
        );
        return Result.success(result);
    }

    @GetMapping("/databases/{dbId}/documents/{docId}")
    public Result<FileInfoDto> getDocumentCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @PathVariable String docId) {
        return Result.success(documentFileService.getFile(dbId, docId, userId));
    }

    @GetMapping("/databases/{dbId}/documents/{docId}/basic")
    public Result<Map<String, Object>> getDocumentBasicCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @PathVariable String docId) {
        return Result.success(documentFileService.getDocumentBasic(dbId, docId, userId));
    }

    @GetMapping("/databases/{dbId}/documents/{docId}/content")
    public Result<Map<String, Object>> getDocumentContentCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @PathVariable String docId) {
        return Result.success(documentFileService.getDocumentContent(dbId, docId, userId));
    }

    @PostMapping("/databases/{dbId}/folders")
    public Result<Map<String, Object>> createFolderCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @RequestBody Map<String, Object> body) {
        String folderName = body.get("folder_name") == null ? "" : body.get("folder_name").toString();
        String parentId = body.get("parent_id") == null ? null : body.get("parent_id").toString();
        return Result.success(documentFileService.createFolder(dbId, folderName, parentId, userId));
    }

    @PutMapping("/databases/{dbId}/documents/{docId}/move")
    public Result<Map<String, Object>> moveDocumentCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @PathVariable String docId,
            @RequestBody Map<String, Object> body) {
        String newParentId = body.get("new_parent_id") == null ? null : body.get("new_parent_id").toString();
        return Result.success(documentFileService.moveDocument(dbId, docId, newParentId, userId));
    }

    @DeleteMapping("/databases/{dbId}/documents/{docId}")
    public Result<Map<String, String>> deleteDocumentCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @PathVariable String docId) {
        documentFileService.deleteFile(dbId, docId, userId);
        return Result.success(Map.of("message", "删除成功"));
    }

    @GetMapping("/databases/{dbId}/documents/{docId}/download")
    public ResponseEntity<InputStreamResource> downloadDocumentCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @PathVariable String docId) {
        DocumentFileService.DownloadFileResult file = documentFileService.downloadFile(dbId, docId, userId);

        MediaType mediaType = (file.contentType() != null && !file.contentType().isBlank())
            ? MediaType.parseMediaType(file.contentType())
            : MediaType.APPLICATION_OCTET_STREAM;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment().filename(file.fileName()).build());
        if (file.fileSize() != null && file.fileSize() > 0) {
            headers.setContentLength(file.fileSize());
        }

        return ResponseEntity.ok()
            .headers(headers)
            .contentType(mediaType)
            .body(new InputStreamResource(file.inputStream()));
    }
}
