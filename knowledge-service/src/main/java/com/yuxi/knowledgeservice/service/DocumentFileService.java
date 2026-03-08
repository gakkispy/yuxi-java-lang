package com.yuxi.knowledgeservice.service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.yuxi.api.task.TaskService;
import com.yuxi.api.task.dto.CreateTaskRequest;
import com.yuxi.api.task.dto.CreateTaskResponse;
import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.common.util.IdGenerator;
import com.yuxi.knowledgeservice.dto.FileInfoDto;
import com.yuxi.knowledgeservice.dto.FileUploadResponseDto;
import com.yuxi.knowledgeservice.dto.KBResponseDto;
import com.yuxi.knowledgeservice.dto.ProcessDocumentRequest;
import com.yuxi.knowledgeservice.entity.DocumentFile;
import com.yuxi.knowledgeservice.repository.DocumentFileRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Document File Service
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DocumentFileService {
    
    private final DocumentFileRepository documentFileRepository;
    private final MinioService minioService;
    private final KnowledgeBaseService knowledgeBaseService;
    private final MilvusDocumentVectorService milvusDocumentVectorService;
    private final KnowledgeGraphOrchestrationService knowledgeGraphOrchestrationService;

    @DubboReference(check = false, group = "yuxi-know", version = "1.0.0")
    private TaskService taskService;
    
    private static final Set<String> ALLOWED_CONTENT_TYPES = new HashSet<>(Arrays.asList(
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/msword",
        "text/plain",
        "text/markdown"
    ));
    
    /**
     * Upload file
     */
    @Transactional
    public FileUploadResponseDto uploadFile(String dbId, MultipartFile file) {
        return uploadFile(dbId, file, null);
    }

    /**
     * Upload file with user scope
     */
    @Transactional
    public FileUploadResponseDto uploadFile(String dbId, MultipartFile file, Integer userId) {
        try {
            // Validate file
            validateFile(file);
            
            // Check if KB exists
            knowledgeBaseService.getKnowledgeBase(dbId, userId);
            
            // Calculate hash for deduplication
            String contentHash = MinioService.calculateHash(file);
            
            // Check for duplicate
            if (documentFileRepository.findByContentHash(contentHash).isPresent()) {
                throw new BusinessException(ErrorCode.CONFLICT, "File with same content already exists");
            }
            
            String fileId = IdGenerator.uuid();
            
            // Upload to MinIO
            String filePath = minioService.uploadMultipartFile(dbId, fileId, file);
            
            // Save metadata
            DocumentFile docFile = new DocumentFile();
            docFile.setFileId(fileId);
            docFile.setDbId(dbId);
            docFile.setFileName(file.getOriginalFilename());
            docFile.setFilePath(filePath);
            docFile.setFileSize(file.getSize());
            docFile.setContentType(file.getContentType());
            docFile.setContentHash(contentHash);
            docFile.setStatus("pending");
            
            documentFileRepository.save(docFile);
            
            // Increment KB file count
            knowledgeBaseService.incrementFileCount(dbId);
            
            log.info("File uploaded: fileId={}, dbId={}, fileName={}", fileId, dbId, file.getOriginalFilename());
            
            return FileUploadResponseDto.builder()
                .fileId(fileId)
                .filePath(filePath)
                .fileSize(file.getSize())
                .contentHash(contentHash)
                .build();
                
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to upload file: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED, e.getMessage());
        }
    }
    
    /**
     * List files
     */
    public PageResponse<FileInfoDto> listFiles(String dbId, PageRequest pageRequest, String status) {
        return listFiles(dbId, pageRequest, status, null);
    }

    /**
     * List files with user scope
     */
    public PageResponse<FileInfoDto> listFiles(String dbId, PageRequest pageRequest, String status, Integer userId) {
        knowledgeBaseService.getKnowledgeBase(dbId, userId);

        Pageable pageable = pageRequest.toPageable();
        Page<DocumentFile> page;
        
        if (status != null && !status.isEmpty()) {
            page = documentFileRepository.findByDbIdAndStatus(dbId, status, pageable);
        } else {
            page = documentFileRepository.findByDbId(dbId, pageable);
        }
        
        return PageResponse.<FileInfoDto>builder()
            .items(page.getContent().stream().map(this::toDto).toList())
            .total(page.getTotalElements())
            .page(page.getNumber() + 1)
            .pageSize(page.getSize())
            .totalPages(page.getTotalPages())
            .build();
    }
    
    /**
     * Get file
     */
    public FileInfoDto getFile(String dbId, String fileId) {
        return getFile(dbId, fileId, null);
    }

    /**
     * Get file with user scope
     */
    public FileInfoDto getFile(String dbId, String fileId, Integer userId) {
        knowledgeBaseService.getKnowledgeBase(dbId, userId);

        DocumentFile file = documentFileRepository.findByDbIdAndFileId(dbId, fileId)
            .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));
        return toDto(file);
    }
    
    /**
     * Delete file
     */
    @Transactional
    public void deleteFile(String dbId, String fileId) {
        deleteFile(dbId, fileId, null);
    }

    /**
     * Delete file with user scope
     */
    @Transactional
    public void deleteFile(String dbId, String fileId, Integer userId) {
        knowledgeBaseService.getKnowledgeBase(dbId, userId);

        DocumentFile file = documentFileRepository.findByDbIdAndFileId(dbId, fileId)
            .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));
        
        try {
            // Delete vectors from Milvus first (best effort)
            milvusDocumentVectorService.deleteDocumentVectors(dbId, fileId);

            // Delete from MinIO
            minioService.deleteFile(file.getFilePath());
            
            // Delete from DB
            documentFileRepository.delete(file);
            
            // Decrement KB file count
            knowledgeBaseService.decrementFileCount(dbId);
            
            log.info("File deleted: fileId={}, dbId={}", fileId, dbId);
            
        } catch (Exception e) {
            log.error("Failed to delete file: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to delete file");
        }
    }
    
    /**
     * Update file status
     */
    @Transactional
    public void updateFileStatus(String fileId, String status, String errorMessage) {
        documentFileRepository.updateFileStatus(fileId, status, errorMessage);
        log.info("File status updated: fileId={}, status={}", fileId, status);
    }
    
    /**
     * Process document (create processing task)
     */
    public String processDocument(String dbId, ProcessDocumentRequest request) {
        return processDocument(dbId, request, null);
    }

    /**
     * Process document with user scope
     */
    public String processDocument(String dbId, ProcessDocumentRequest request, Integer userId) {
        DocumentFile file = documentFileRepository.findByDbIdAndFileId(dbId, request.getFileId())
            .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));

        knowledgeBaseService.getKnowledgeBase(dbId, userId);
        
        if ("processing".equals(file.getStatus())) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "File is already being processed");
        }
        
        if ("completed".equals(file.getStatus())) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "File has already been processed");
        }
        
        // Update parser type
        file.setParserType(request.getParserType());
        file.setStatus("processing");
        documentFileRepository.save(file);
        
        // Create task via Task Service Dubbo
        KBResponseDto kb = knowledgeBaseService.getKnowledgeBase(dbId, userId);
        Map<String, String> taskParams = new HashMap<>();
        taskParams.put("fileId", file.getFileId());
        taskParams.put("dbId", dbId);
        taskParams.put("filePath", file.getFilePath());
        taskParams.put("parserType", file.getParserType());

        CreateTaskRequest taskRequest = CreateTaskRequest.builder()
            .taskType("document_parse")
            .params(taskParams)
            .userId(kb.getUserId())
            .priority(5)
            .build();

        CreateTaskResponse taskResponse = taskService.createTask(taskRequest);
        String taskId = (taskResponse != null && taskResponse.getTask() != null)
            ? taskResponse.getTask().getTaskId()
            : IdGenerator.uuid();
        
        log.info("Document processing initiated: fileId={}, taskId={}, parser={}", 
            request.getFileId(), taskId, request.getParserType());
        
        return taskId;
    }
    
    /**
     * Validate file
     */
    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "File is empty");
        }
        
        if (file.getSize() > 100 * 1024 * 1024) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "File size exceeds 100MB limit");
        }
        
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, 
                "Unsupported file type. Allowed: PDF, DOCX, DOC, TXT, MD");
        }
    }
    
    /**
     * Convert to DTO
     */
    private FileInfoDto toDto(DocumentFile file) {
        return FileInfoDto.builder()
            .fileId(file.getFileId())
            .fileName(file.getFileName())
            .filePath(file.getFilePath())
            .markdownFilePath(file.getMarkdownFilePath())
            .fileSize(file.getFileSize())
            .contentType(file.getContentType())
            .status(file.getStatus())
            .parserType(file.getParserType())
            .errorMessage(file.getErrorMessage())
                .parentId(file.getParentId())
                .isFolder(Boolean.TRUE.equals(file.getIsFolder()))
            .createdAt(file.getCreatedAt())
            .updatedAt(file.getUpdatedAt())
            .build();
    }

    public Map<String, Object> addDocumentsCompat(String dbId, List<String> items, Map<String, Object> params, Integer userId) {
        knowledgeBaseService.getKnowledgeBase(dbId, userId);

        boolean autoIndex = params != null && Boolean.TRUE.equals(params.get("auto_index"));
        String parserType = params != null && params.get("parser_type") != null
            ? params.get("parser_type").toString()
            : "default";

        List<Map<String, Object>> processedItems = new ArrayList<>();
        int failed = 0;

        for (String item : items) {
            if (item == null || item.trim().isEmpty()) {
                failed++;
                processedItems.add(Map.of(
                    "item", "",
                    "status", "failed",
                    "error", "item is empty"
                ));
                continue;
            }

            String fileId = item.trim();
            if (documentFileRepository.findByDbIdAndFileId(dbId, fileId).isEmpty()) {
                failed++;
                processedItems.add(Map.of(
                    "item", fileId,
                    "status", "failed",
                    "error", "file_id not found in database"
                ));
                continue;
            }

            try {
                if (autoIndex) {
                    int chunkCount = indexDocumentLocally(dbId, fileId, parserType);
                    processedItems.add(Map.of(
                        "item", fileId,
                        "status", "completed",
                        "chunk_count", chunkCount
                    ));
                } else {
                    parseDocumentLocally(dbId, fileId, parserType);
                    processedItems.add(Map.of(
                        "item", fileId,
                        "status", "parsed"
                    ));
                }
            } catch (Exception exception) {
                failed++;
                processedItems.add(Map.of(
                    "item", fileId,
                    "status", "failed",
                    "error", Objects.toString(exception.getMessage(), "unknown error")
                ));
            }
        }

        Map<String, Object> summary = new HashMap<>();
        summary.put("db_id", dbId);
        summary.put("submitted", processedItems.size());
        summary.put("failed", failed);
        summary.put("items", processedItems);
        return summary;
    }

    public Map<String, Object> processDocumentsCompat(String dbId, List<String> fileIds,
                                                      Map<String, Object> params, Integer userId,
                                                      String mode) {
        knowledgeBaseService.getKnowledgeBase(dbId, userId);

        String parserType = params != null && params.get("parser_type") != null
            ? params.get("parser_type").toString()
            : "default";

        List<Map<String, Object>> processedItems = new ArrayList<>();
        int failed = 0;

        for (String fileId : fileIds) {
            try {
                if ("index".equalsIgnoreCase(mode)) {
                    int chunkCount = indexDocumentLocally(dbId, fileId, parserType);
                    processedItems.add(Map.of(
                        "file_id", fileId,
                        "status", "completed",
                        "chunk_count", chunkCount,
                        "mode", mode
                    ));
                } else {
                    parseDocumentLocally(dbId, fileId, parserType);
                    processedItems.add(Map.of(
                        "file_id", fileId,
                        "status", "parsed",
                        "mode", mode
                    ));
                }
            } catch (Exception exception) {
                failed++;
                processedItems.add(Map.of(
                    "file_id", Objects.toString(fileId, ""),
                    "status", "failed",
                    "error", exception.getMessage(),
                    "mode", mode
                ));
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("items", processedItems);
        result.put("submitted", processedItems.size());
        result.put("failed", failed);
        return result;
    }

    public DownloadFileResult downloadFile(String dbId, String fileId, Integer userId) {
        knowledgeBaseService.getKnowledgeBase(dbId, userId);

        DocumentFile file = documentFileRepository.findByDbIdAndFileId(dbId, fileId)
            .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));

        if (Boolean.TRUE.equals(file.getIsFolder())) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "Folder cannot be downloaded");
        }

        try {
            InputStream stream = minioService.downloadFile(file.getFilePath());
            return new DownloadFileResult(stream, file.getFileName(), file.getContentType(), file.getFileSize());
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND,
                "Failed to download file from storage: " + exception.getMessage());
        }
    }

    public record DownloadFileResult(InputStream inputStream, String fileName, String contentType, Long fileSize) {
    }

    public Map<String, Object> getDocumentBasic(String dbId, String fileId, Integer userId) {
        FileInfoDto file = getFile(dbId, fileId, userId);
        Map<String, Object> basic = new HashMap<>();
        basic.put("file_id", file.getFileId());
        basic.put("filename", file.getFileName());
        basic.put("status", file.getStatus());
        basic.put("content_type", file.getContentType());
        basic.put("file_size", file.getFileSize());
        basic.put("is_folder", Boolean.TRUE.equals(file.getIsFolder()));
        basic.put("parent_id", file.getParentId());
        basic.put("markdown_file_path", file.getMarkdownFilePath());
        basic.put("updated_at", file.getUpdatedAt());
        return basic;
    }

    public Map<String, Object> getDocumentContent(String dbId, String fileId, Integer userId) {
        knowledgeBaseService.getKnowledgeBase(dbId, userId);

        DocumentFile file = documentFileRepository.findByDbIdAndFileId(dbId, fileId)
            .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));

        if (Boolean.TRUE.equals(file.getIsFolder())) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "Folder has no document content");
        }

        String contentPath = (file.getMarkdownFilePath() != null && !file.getMarkdownFilePath().isBlank())
            ? file.getMarkdownFilePath()
            : file.getFilePath();

        try (InputStream inputStream = minioService.downloadFile(contentPath)) {
            byte[] bytes = readAllBytes(inputStream);
            String content = new String(bytes, StandardCharsets.UTF_8);
            Map<String, Object> result = new HashMap<>();
            result.put("file_id", fileId);
            result.put("db_id", dbId);
            result.put("content", content);
            result.put("length", content.length());
            result.put("message", "success");
            return result;
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                "Failed to read document content: " + exception.getMessage());
        }
    }

    @Transactional
    public Map<String, Object> createFolder(String dbId, String folderName, String parentId, Integer userId) {
        knowledgeBaseService.getKnowledgeBase(dbId, userId);

        if (folderName == null || folderName.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "folder_name is required");
        }

        if (parentId != null && !parentId.isBlank()) {
            DocumentFile parent = documentFileRepository.findByDbIdAndFileId(dbId, parentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND, "parent folder not found"));
            if (!Boolean.TRUE.equals(parent.getIsFolder())) {
                throw new BusinessException(ErrorCode.INVALID_PARAMS, "parent_id must be a folder");
            }
        }

        DocumentFile folder = new DocumentFile();
        folder.setFileId(IdGenerator.uuid());
        folder.setDbId(dbId);
        folder.setFileName(folderName.trim());
        folder.setFilePath("folder://" + dbId + "/" + folder.getFileId());
        folder.setFileSize(0L);
        folder.setContentType("application/x-folder");
        folder.setContentHash(null);
        folder.setStatus("completed");
        folder.setParserType("folder");
        folder.setParentId((parentId == null || parentId.isBlank()) ? null : parentId);
        folder.setIsFolder(true);

        documentFileRepository.save(folder);

        Map<String, Object> result = new HashMap<>();
        result.put("message", "success");
        result.put("folder", toDto(folder));
        return result;
    }

    @Transactional
    public Map<String, Object> moveDocument(String dbId, String fileId, String newParentId, Integer userId) {
        knowledgeBaseService.getKnowledgeBase(dbId, userId);

        DocumentFile node = documentFileRepository.findByDbIdAndFileId(dbId, fileId)
            .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));

        String normalizedParent = (newParentId == null || newParentId.isBlank()) ? null : newParentId;
        if (normalizedParent != null) {
            if (Objects.equals(fileId, normalizedParent)) {
                throw new BusinessException(ErrorCode.INVALID_PARAMS, "Cannot move item under itself");
            }
            DocumentFile parent = documentFileRepository.findByDbIdAndFileId(dbId, normalizedParent)
                .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND, "target parent not found"));
            if (!Boolean.TRUE.equals(parent.getIsFolder())) {
                throw new BusinessException(ErrorCode.INVALID_PARAMS, "new_parent_id must be a folder");
            }
        }

        node.setParentId(normalizedParent);
        documentFileRepository.save(node);

        return Map.of(
            "message", "success",
            "file_id", fileId,
            "new_parent_id", normalizedParent
        );
    }

    @Transactional
    public Map<String, Object> fetchUrlToDocument(String url, String dbId, Integer userId) {
        if (url == null || url.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "url is required");
        }

        String effectiveDbId = (dbId == null || dbId.isBlank()) ? null : dbId;
        if (effectiveDbId != null) {
            knowledgeBaseService.getKnowledgeBase(effectiveDbId, userId);
        }

        try {
            HttpClient client = HttpClient.newBuilder().build();
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", "knowledge-service-url-fetcher/1.0")
                .GET()
                .build();
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "URL fetch failed with status=" + response.statusCode());
            }

            byte[] body = response.body();
            if (body == null || body.length == 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "Fetched URL has empty body");
            }

            String targetDbId = effectiveDbId == null ? "default" : effectiveDbId;
            String fileId = IdGenerator.uuid();
            String fileName = sanitizeFilenameFromUrl(url);
            String contentType = Objects.toString(response.headers().firstValue("Content-Type").orElse("text/html"), "text/html");
            String contentHash = MinioService.calculateHash(new ByteArrayInputStream(body));
            String filePath = minioService.uploadFile(targetDbId, fileId, fileName,
                new ByteArrayInputStream(body), body.length, contentType);

            DocumentFile docFile = new DocumentFile();
            docFile.setFileId(fileId);
            docFile.setDbId(targetDbId);
            docFile.setFileName(fileName);
            docFile.setFilePath(filePath);
            docFile.setFileSize((long) body.length);
            docFile.setContentType(contentType);
            docFile.setContentHash(contentHash);
            docFile.setStatus("pending");
            docFile.setParserType("url");
            docFile.setIsFolder(false);
            documentFileRepository.save(docFile);

            if (effectiveDbId != null) {
                knowledgeBaseService.incrementFileCount(effectiveDbId);
            }

            return Map.of(
                "status", "success",
                "file_id", fileId,
                "db_id", targetDbId,
                "filename", fileName,
                "file_path", filePath,
                "content_hash", contentHash,
                "size", body.length
            );
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                "Failed to fetch URL: " + exception.getMessage());
        }
    }

    public List<String> getSupportedFileTypes() {
        return List.of(".pdf", ".docx", ".doc", ".txt", ".md");
    }

    public Map<String, Object> renderMarkdown(MultipartFile file) {
        try {
            String markdown = new String(file.getBytes(), StandardCharsets.UTF_8);
            return Map.of(
                "message", "success",
                "markdown_content", markdown
            );
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                "Failed to parse markdown: " + exception.getMessage());
        }
    }

    @Transactional
    protected void parseDocumentLocally(String dbId, String fileId, String parserType) {
        DocumentFile file = documentFileRepository.findByDbIdAndFileId(dbId, fileId)
            .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));

        file.setParserType(parserType);
        file.setStatus("processing");
        file.setErrorMessage(null);
        documentFileRepository.save(file);

        try (InputStream inputStream = minioService.downloadFile(file.getFilePath())) {
            byte[] bytes = readAllBytes(inputStream);
            String markdown = toMarkdown(file, bytes, parserType);

            String markdownPath = minioService.uploadFile(
                dbId,
                file.getFileId(),
                file.getFileName() + ".parsed.md",
                new ByteArrayInputStream(markdown.getBytes(StandardCharsets.UTF_8)),
                markdown.getBytes(StandardCharsets.UTF_8).length,
                "text/markdown"
            );

            file.setMarkdownFilePath(markdownPath);
            file.setStatus("parsed");
            file.setErrorMessage(null);
            documentFileRepository.save(file);
        } catch (Exception exception) {
            file.setStatus("failed");
            file.setErrorMessage(exception.getMessage());
            documentFileRepository.save(file);
            throw new BusinessException(ErrorCode.FILE_PROCESSING_FAILED, exception.getMessage());
        }
    }

    @Transactional
    protected int indexDocumentLocally(String dbId, String fileId, String parserType) {
        DocumentFile file = documentFileRepository.findByDbIdAndFileId(dbId, fileId)
            .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));

        if (file.getMarkdownFilePath() == null || file.getMarkdownFilePath().isBlank()) {
            parseDocumentLocally(dbId, fileId, parserType);
            file = documentFileRepository.findByDbIdAndFileId(dbId, fileId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));
        }

        file.setParserType(parserType);
        file.setStatus("processing");
        file.setErrorMessage(null);
        documentFileRepository.save(file);

        String indexSourcePath = (file.getMarkdownFilePath() != null && !file.getMarkdownFilePath().isBlank())
            ? file.getMarkdownFilePath()
            : file.getFilePath();

        try (InputStream inputStream = minioService.downloadFile(indexSourcePath)) {
            byte[] contentBytes = readAllBytes(inputStream);
            int chunkCount = milvusDocumentVectorService.indexDocument(dbId, file.getFileId(), file.getFileName(), contentBytes);

            file.setStatus("completed");
            file.setErrorMessage(null);
            documentFileRepository.save(file);

            knowledgeGraphOrchestrationService.triggerIncrementalBuildAsync(dbId, file.getFileId());
            return chunkCount;
        } catch (Exception exception) {
            file.setStatus("failed");
            file.setErrorMessage(exception.getMessage());
            documentFileRepository.save(file);
            throw new BusinessException(ErrorCode.FILE_PROCESSING_FAILED, exception.getMessage());
        }
    }

    private byte[] readAllBytes(InputStream inputStream) {
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = inputStream.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to read file bytes");
        }
    }

    private String sanitizeFilenameFromUrl(String url) {
        try {
            URI uri = URI.create(url);
            String path = uri.getPath();
            if (path == null || path.isBlank() || path.endsWith("/")) {
                return "fetched-url.html";
            }
            String candidate = path.substring(path.lastIndexOf('/') + 1);
            if (!candidate.contains(".")) {
                return candidate + ".html";
            }
            return candidate;
        } catch (Exception ignored) {
            return "fetched-url.html";
        }
    }

    private String toMarkdown(DocumentFile file, byte[] bytes, String parserType) {
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        String fileName = file.getFileName() == null ? "" : file.getFileName().toLowerCase();

        if (contentType.startsWith("text/")
            || fileName.endsWith(".md")
            || fileName.endsWith(".txt")
            || fileName.endsWith(".html")
            || fileName.endsWith(".htm")) {
            return new String(bytes, StandardCharsets.UTF_8);
        }

        return "# Parsed Document\n\n"
            + "- file: " + file.getFileName() + "\n"
            + "- parser_type: " + parserType + "\n"
            + "- content_type: " + file.getContentType() + "\n\n"
            + "This binary document has been parsed into placeholder markdown content by knowledge-service.";
    }
}
