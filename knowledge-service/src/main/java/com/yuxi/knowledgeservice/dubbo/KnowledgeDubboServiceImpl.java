package com.yuxi.knowledgeservice.dubbo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import org.apache.dubbo.config.annotation.DubboService;

import com.yuxi.api.common.PaginationMeta;
import com.yuxi.api.common.PaginationRequest;
import com.yuxi.api.common.Status;
import com.yuxi.api.knowledge.KnowledgeService;
import com.yuxi.api.knowledge.dto.CreateKBRequest;
import com.yuxi.api.knowledge.dto.CreateKBResponse;
import com.yuxi.api.knowledge.dto.DeleteFileRequest;
import com.yuxi.api.knowledge.dto.DeleteFileResponse;
import com.yuxi.api.knowledge.dto.DeleteKBRequest;
import com.yuxi.api.knowledge.dto.DeleteKBResponse;
import com.yuxi.api.knowledge.dto.FileInfo;
import com.yuxi.api.knowledge.dto.GetKBRequest;
import com.yuxi.api.knowledge.dto.GetKBResponse;
import com.yuxi.api.knowledge.dto.KBInfo;
import com.yuxi.api.knowledge.dto.ListFilesRequest;
import com.yuxi.api.knowledge.dto.ListFilesResponse;
import com.yuxi.api.knowledge.dto.ListKBRequest;
import com.yuxi.api.knowledge.dto.ListKBResponse;
import com.yuxi.api.knowledge.dto.ProcessDocumentRequest;
import com.yuxi.api.knowledge.dto.ProcessDocumentResponse;
import com.yuxi.api.knowledge.dto.UpdateKBRequest;
import com.yuxi.api.knowledge.dto.UpdateKBResponse;
import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.knowledgeservice.dto.FileInfoDto;
import com.yuxi.knowledgeservice.dto.KBResponseDto;
import com.yuxi.knowledgeservice.service.DocumentFileService;
import com.yuxi.knowledgeservice.service.KnowledgeBaseService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Knowledge Dubbo Service Implementation
 */
@Slf4j
@DubboService(version = "1.0.0", group = "yuxi-know")
@RequiredArgsConstructor
public class KnowledgeDubboServiceImpl implements KnowledgeService {
    
    private final KnowledgeBaseService knowledgeBaseService;
    private final DocumentFileService documentFileService;
    
    @Override
    public CreateKBResponse createKnowledgeBase(CreateKBRequest request) {
        try {
            log.info("Creating knowledge base: name={}, userId={}", request.getName(), request.getUserId());
            
            com.yuxi.knowledgeservice.dto.CreateKBRequest internalRequest = new com.yuxi.knowledgeservice.dto.CreateKBRequest();
            internalRequest.setName(request.getName());
            internalRequest.setDescription(request.getDescription());
            internalRequest.setKbType(request.getKbType());
            internalRequest.setConfig(request.getConfig() != null ? new HashMap<>(request.getConfig()) : new HashMap<>());
            internalRequest.setUserId(request.getUserId());
            
            KBResponseDto kb = knowledgeBaseService.createKnowledgeBase(internalRequest);
            
            CreateKBResponse response = new CreateKBResponse();
            response.setStatus(Status.success());
            response.setDbId(kb.getDbId());
            response.setName(kb.getName());
            response.setDescription(kb.getDescription());
            response.setKbType(kb.getKbType());
            response.setCreatedAt(kb.getCreatedAt() != null ? kb.getCreatedAt().toString() : null);
            response.setUpdatedAt(kb.getUpdatedAt() != null ? kb.getUpdatedAt().toString() : null);
            
            log.info("Knowledge base created successfully: dbId={}", kb.getDbId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error creating knowledge base: {}", e.getMessage());
            CreateKBResponse response = new CreateKBResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error creating knowledge base", e);
            CreateKBResponse response = new CreateKBResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(),"Failed to create knowledge base: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public ListKBResponse listKnowledgeBases(ListKBRequest request) {
        try {
            log.info("Listing knowledge bases: userId={}, kbType={}", request.getUserId(), request.getKbType());
            
            PaginationRequest pagination = request.getPagination();
            int page = pagination != null && pagination.getPage() != null ? pagination.getPage() - 1 : 0;
            int pageSize = pagination != null && pagination.getPageSize() != null ? pagination.getPageSize() : 20;
            
            PageRequest pageRequest = new PageRequest();
            pageRequest.setPage(page);
            pageRequest.setPageSize(pageSize);
            
            PageResponse<KBResponseDto> pageResponse = knowledgeBaseService.listKnowledgeBases(
                pageRequest,
                request.getUserId(),
                request.getKbType()
            );
            
            List<KBInfo> kbInfos = pageResponse.getItems().stream()
                .map(kb -> {
                    KBInfo info = new KBInfo();
                    info.setDbId(kb.getDbId());
                    info.setName(kb.getName());
                    info.setDescription(kb.getDescription());
                    info.setKbType(kb.getKbType());
                    info.setCreatedAt(kb.getCreatedAt() != null ? kb.getCreatedAt().toString() : null);
                    info.setUpdatedAt(kb.getUpdatedAt() != null ? kb.getUpdatedAt().toString() : null);
                    return info;
                })
                .toList();
            
            PaginationMeta paginationMeta = new PaginationMeta();
            paginationMeta.setPage(pageResponse.getPage());
            paginationMeta.setPageSize(pageResponse.getPageSize());
            paginationMeta.setTotal((long) pageResponse.getTotal());
            paginationMeta.setTotalPages(pageResponse.getTotalPages());
            
            ListKBResponse response = new ListKBResponse();
            response.setStatus(Status.success());
            response.setKnowledgeBases(kbInfos);
            response.setPagination(paginationMeta);
            
            log.info("Retrieved {} knowledge bases", kbInfos.size());
            return response;
            
        } catch (Exception e) {
            log.error("Error listing knowledge bases", e);
            ListKBResponse response = new ListKBResponse();
            response.setStatus(Status.error(ErrorCode.KNOWLEDGE_BASE_NOT_FOUND.getCode(), "Failed to list knowledge bases: " + e.getMessage()));
            response.setKnowledgeBases(new ArrayList<>());
            return response;
        }
    }
    
    @Override
    public GetKBResponse getKnowledgeBase(GetKBRequest request) {
        try {
            log.info("Getting knowledge base: dbId={}", request.getDbId());
            
            KBResponseDto kb = knowledgeBaseService.getKnowledgeBase(request.getDbId());
            
            GetKBResponse response = new GetKBResponse();
            response.setStatus(Status.success());
            response.setDbId(kb.getDbId());
            response.setName(kb.getName());
            response.setDescription(kb.getDescription());
            response.setKbType(kb.getKbType());
            response.setCreatedAt(kb.getCreatedAt() != null ? kb.getCreatedAt().toString() : null);
            response.setUpdatedAt(kb.getUpdatedAt() != null ? kb.getUpdatedAt().toString() : null);
            
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error getting knowledge base: {}", e.getMessage());
            GetKBResponse response = new GetKBResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error getting knowledge base", e);
            GetKBResponse response = new GetKBResponse();
            response.setStatus(Status.error(ErrorCode.KNOWLEDGE_BASE_NOT_FOUND.getCode(),"Failed to get knowledge base: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public UpdateKBResponse updateKnowledgeBase(UpdateKBRequest request) {
        try {
            log.info("Updating knowledge base: dbId={}", request.getDbId());
            
            com.yuxi.knowledgeservice.dto.UpdateKBRequest internalRequest = new com.yuxi.knowledgeservice.dto.UpdateKBRequest();
            internalRequest.setName(request.getName());
            internalRequest.setDescription(request.getDescription());
            internalRequest.setConfig(request.getConfig() != null ? new HashMap<>(request.getConfig()) : null);
            
            KBResponseDto kb = knowledgeBaseService.updateKnowledgeBase(request.getDbId(), internalRequest);
            
            UpdateKBResponse response = new UpdateKBResponse();
            response.setStatus(Status.success());
            response.setDbId(kb.getDbId());
            response.setName(kb.getName());
            response.setDescription(kb.getDescription());
            response.setKbType(kb.getKbType());
            response.setUpdatedAt(kb.getUpdatedAt() != null ? kb.getUpdatedAt().toString() : null);
            
            log.info("Knowledge base updated successfully: dbId={}", request.getDbId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error updating knowledge base: {}", e.getMessage());
            UpdateKBResponse response = new UpdateKBResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error updating knowledge base", e);
            UpdateKBResponse response = new UpdateKBResponse();
            response.setStatus(Status.error(ErrorCode.KNOWLEDGE_BASE_NOT_FOUND.getCode(), "Failed to update knowledge base: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public DeleteKBResponse deleteKnowledgeBase(DeleteKBRequest request) {
        try {
            log.info("Deleting knowledge base: dbId={}", request.getDbId());
            
            knowledgeBaseService.deleteKnowledgeBase(request.getDbId());
            
            DeleteKBResponse response = new DeleteKBResponse();
            response.setStatus(Status.success());
            
            log.info("Knowledge base deleted successfully: dbId={}", request.getDbId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error deleting knowledge base: {}", e.getMessage());
            DeleteKBResponse response = new DeleteKBResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error deleting knowledge base", e);
            DeleteKBResponse response = new DeleteKBResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(),"Failed to delete knowledge base: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public ListFilesResponse listFiles(ListFilesRequest request) {
        try {
            log.info("Listing files: dbId={}, status={}", request.getDbId(), request.getStatus());
            
            PaginationRequest pagination = request.getPagination();
            int page = pagination != null && pagination.getPage() != null ? pagination.getPage() - 1 : 0;
            int pageSize = pagination != null && pagination.getPageSize() != null ? pagination.getPageSize() : 20;
            
            PageRequest pageRequest = PageRequest.builder().page(page).pageSize(pageSize).build();
            
            PageResponse<FileInfoDto> pageResponse = documentFileService.listFiles(
                request.getDbId(),
                pageRequest,
                request.getStatus()
            );
            
            List<FileInfo> fileInfos = pageResponse.getItems().stream()
                .map(file -> {
                    FileInfo info = new FileInfo();
                    info.setFileId(file.getFileId());
                    info.setFileName(file.getFileName());
                    info.setFilePath(file.getFilePath());
                    info.setFileSize(file.getFileSize());
                    info.setMimeType(file.getContentType());
                    info.setStatus(file.getStatus());
                    // info.setError(file.getError());
                    info.setCreatedAt(file.getCreatedAt() != null ? file.getCreatedAt().toString() : null);
                    info.setUpdatedAt(file.getUpdatedAt() != null ? file.getUpdatedAt().toString() : null);
                    return info;
                })
                .toList();
            
            PaginationMeta paginationMeta = new PaginationMeta();
            paginationMeta.setPage(pageResponse.getPage());
            paginationMeta.setPageSize(pageResponse.getPageSize());
            paginationMeta.setTotal((long) pageResponse.getTotal());
            paginationMeta.setTotalPages(pageResponse.getTotalPages());
            
            ListFilesResponse response = new ListFilesResponse();
            response.setStatus(Status.success());
            response.setFiles(fileInfos);
            response.setPagination(paginationMeta);
            
            log.info("Retrieved {} files for dbId={}", fileInfos.size(), request.getDbId());
            return response;
            
        } catch (Exception e) {
            log.error("Error listing files", e);
            ListFilesResponse response = new ListFilesResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to list files: " + e.getMessage()));
            response.setFiles(new ArrayList<>());
            return response;
        }
    }
    
    @Override
    public DeleteFileResponse deleteFile(DeleteFileRequest request) {
        try {
            log.info("Deleting file: dbId={}, fileId={}", request.getDbId(), request.getFileId());
            
            documentFileService.deleteFile(request.getDbId(), request.getFileId());
            
            DeleteFileResponse response = new DeleteFileResponse();
            response.setStatus(Status.success());
            
            log.info("File deleted successfully: fileId={}", request.getFileId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error deleting file: {}", e.getMessage());
            DeleteFileResponse response = new DeleteFileResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error deleting file", e);
            DeleteFileResponse response = new DeleteFileResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to delete file: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public ProcessDocumentResponse processDocument(ProcessDocumentRequest request) {
        try {
            log.info("Processing document: dbId={}, filePath={}", request.getDbId(), request.getFilePath());
            
            com.yuxi.knowledgeservice.dto.ProcessDocumentRequest internalRequest = new com.yuxi.knowledgeservice.dto.ProcessDocumentRequest();
            internalRequest.setFileId(request.getFilePath());
            internalRequest.setParserType(request.getParserType());
            internalRequest.setOptions(request.getOptions() != null ? new HashMap<>(request.getOptions()) : new HashMap<>());
            
            String taskId = documentFileService.processDocument(request.getDbId(), internalRequest);
            
            ProcessDocumentResponse response = new ProcessDocumentResponse();
            response.setStatus(Status.success());
            response.setTaskId(taskId);
            response.setTaskStatus("pending");
            
            log.info("Document processing initiated: taskId={}", taskId);
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error processing document: {}", e.getMessage());
            ProcessDocumentResponse response = new ProcessDocumentResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error processing document", e);
            ProcessDocumentResponse response = new ProcessDocumentResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to process document: " + e.getMessage()));
            return response;
        }
    }
}
