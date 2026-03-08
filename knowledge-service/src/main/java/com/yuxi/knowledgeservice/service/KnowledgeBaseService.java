package com.yuxi.knowledgeservice.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.common.util.IdGenerator;
import com.yuxi.knowledgeservice.dto.CreateKBRequest;
import com.yuxi.knowledgeservice.dto.KBResponseDto;
import com.yuxi.knowledgeservice.dto.UpdateKBRequest;
import com.yuxi.knowledgeservice.entity.KnowledgeBase;
import com.yuxi.knowledgeservice.repository.DocumentFileRepository;
import com.yuxi.knowledgeservice.repository.KnowledgeBaseRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Knowledge Base Service
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class KnowledgeBaseService {
    
    private final KnowledgeBaseRepository knowledgeBaseRepository;
    private final DocumentFileRepository documentFileRepository;
    private final MilvusCollectionLifecycleService milvusCollectionLifecycleService;
    private final ObjectMapper objectMapper;
    
    /**
     * Create knowledge base
     */
    @Transactional
    public KBResponseDto createKnowledgeBase(CreateKBRequest request) {
        String normalizedKbType = normalizeKbType(request.getKbType());

        // Check if name already exists for this user
        if (knowledgeBaseRepository.existsByNameAndUserId(request.getName(), request.getUserId())) {
            throw new BusinessException(ErrorCode.CONFLICT, "Knowledge base with this name already exists");
        }
        
        String dbId = IdGenerator.uuid();

        milvusCollectionLifecycleService.ensureCollection(dbId);

        try {
            KnowledgeBase kb = new KnowledgeBase();
            kb.setDbId(dbId);
            kb.setName(request.getName());
            kb.setDescription(request.getDescription());
            kb.setKbType(normalizedKbType);
            kb.setUserId(request.getUserId());
            kb.setFileCount(0);

            kb = knowledgeBaseRepository.save(kb);

            log.info("Knowledge base created: dbId={}, name={}, userId={}, kbType={}",
                dbId, request.getName(), request.getUserId(), normalizedKbType);

            return toDto(kb);
        } catch (Exception exception) {
            try {
                milvusCollectionLifecycleService.dropCollection(dbId);
            } catch (Exception cleanupException) {
                log.warn("Milvus cleanup failed after KB create failure: dbId={}, error={}",
                    dbId, cleanupException.getMessage());
            }
            throw exception;
        }
    }
    
    /**
     * Get knowledge base
     */
    public KBResponseDto getKnowledgeBase(String dbId) {
        KnowledgeBase kb = findKnowledgeBase(dbId, null);
        return toDto(kb);
    }

    /**
     * Get knowledge base by user scope
     */
    public KBResponseDto getKnowledgeBase(String dbId, Integer userId) {
        KnowledgeBase kb = findKnowledgeBase(dbId, userId);
        return toDto(kb);
    }
    
    /**
     * List knowledge bases
     */
    public PageResponse<KBResponseDto> listKnowledgeBases(PageRequest pageRequest, 
                                                          Integer userId, 
                                                          String kbType) {
        Pageable pageable = pageRequest.toPageable();
        Page<KnowledgeBase> page;
        String normalizedKbType = normalizeKbTypeFilter(kbType);
        
        if (normalizedKbType != null && !normalizedKbType.isEmpty()) {
            page = knowledgeBaseRepository.findByUserIdAndKbType(userId, normalizedKbType, pageable);
        } else {
            page = knowledgeBaseRepository.findByUserId(userId, pageable);
        }
        
        return PageResponse.<KBResponseDto>builder()
            .items(page.getContent().stream().map(this::toDto).toList())
            .total(page.getTotalElements())
            .page(page.getNumber() + 1)
            .pageSize(page.getSize())
            .totalPages(page.getTotalPages())
            .build();
    }

    /**
     * List knowledge bases (non-paged)
     */
    public List<KBResponseDto> listKnowledgeBases(Integer userId, String kbType) {
        String normalizedKbType = normalizeKbTypeFilter(kbType);
        List<KnowledgeBase> all = knowledgeBaseRepository.findByUserId(userId);
        List<KBResponseDto> results = new ArrayList<>();

        for (KnowledgeBase kb : all) {
            if (normalizedKbType == null || normalizedKbType.equals(kb.getKbType())) {
                results.add(toDto(kb));
            }
        }

        return results;
    }

    public List<KBResponseDto> listAccessibleKnowledgeBases(Integer userId, String userRole, Integer departmentId) {
        List<KnowledgeBase> all = knowledgeBaseRepository.findAll();
        List<KBResponseDto> result = new ArrayList<>();
        boolean isSuperAdmin = userRole != null && "superadmin".equalsIgnoreCase(userRole);

        for (KnowledgeBase kb : all) {
            if (isSuperAdmin || Objects.equals(kb.getUserId(), userId) || isAccessibleByShareConfig(kb, departmentId)) {
                result.add(toDto(kb));
            }
        }
        return result;
    }

    @Transactional
    public void updateCompatibilityConfig(String dbId, Integer userId,
                                          Map<String, Object> shareConfig,
                                          Map<String, Object> additionalParams) {
        KnowledgeBase kb = findKnowledgeBase(dbId, userId);
        if (shareConfig != null) {
            kb.setShareConfig(writeJson(shareConfig));
        }
        if (additionalParams != null) {
            kb.setAdditionalParams(writeJson(additionalParams));
        }
        knowledgeBaseRepository.save(kb);
    }

    public Map<String, Object> getAdditionalParams(String dbId) {
        KnowledgeBase kb = findKnowledgeBase(dbId, null);
        return new HashMap<>(getAdditionalParamsInternal(kb));
    }

    @Transactional
    public void upsertAdditionalParam(String dbId, String key, Object value) {
        if (key == null || key.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "additional param key is required");
        }

        KnowledgeBase kb = findKnowledgeBase(dbId, null);
        Map<String, Object> current = new HashMap<>(getAdditionalParamsInternal(kb));
        current.put(key, value);
        kb.setAdditionalParams(writeJson(current));
        knowledgeBaseRepository.save(kb);
    }

    public String getAdditionalParamAsString(String dbId, String key) {
        Map<String, Object> current = getAdditionalParams(dbId);
        Object value = current.get(key);
        return value == null ? null : value.toString();
    }

    /**
     * Statistics for current user
     */
    public Map<String, Object> getStatistics(Integer userId) {
        List<KnowledgeBase> allKb = knowledgeBaseRepository.findByUserId(userId);

        long totalKnowledgeBases = allKb.size();
        long totalFiles = 0;
        long completedFiles = 0;
        long failedFiles = 0;
        long pendingFiles = 0;

        for (KnowledgeBase kb : allKb) {
            totalFiles += documentFileRepository.countByDbId(kb.getDbId());
            completedFiles += documentFileRepository.countByDbIdAndStatus(kb.getDbId(), "completed");
            failedFiles += documentFileRepository.countByDbIdAndStatus(kb.getDbId(), "failed");
            pendingFiles += documentFileRepository.countByDbIdAndStatus(kb.getDbId(), "pending");
            pendingFiles += documentFileRepository.countByDbIdAndStatus(kb.getDbId(), "processing");
        }

        Map<String, Object> stats = new HashMap<>();
        stats.put("knowledge_bases", totalKnowledgeBases);
        stats.put("files", totalFiles);
        stats.put("files_completed", completedFiles);
        stats.put("files_failed", failedFiles);
        stats.put("files_pending", pendingFiles);
        stats.put("kb_types", List.of("milvus"));
        return stats;
    }

    public Map<String, Object> exportKnowledgeBase(String dbId, Integer userId) {
        KnowledgeBase kb = findKnowledgeBase(dbId, userId);
        List<Map<String, Object>> files = documentFileRepository.findByDbId(dbId).stream()
            .map(file -> {
                Map<String, Object> item = new HashMap<>();
                item.put("file_id", file.getFileId());
                item.put("filename", file.getFileName());
                item.put("status", file.getStatus());
                item.put("content_type", file.getContentType());
                item.put("file_size", file.getFileSize());
                item.put("created_at", file.getCreatedAt());
                item.put("updated_at", file.getUpdatedAt());
                item.put("is_folder", Boolean.TRUE.equals(file.getIsFolder()));
                item.put("parent_id", file.getParentId());
                return item;
            })
            .toList();

        Map<String, Object> database = new HashMap<>();
        database.put("db_id", kb.getDbId());
        database.put("name", kb.getName());
        database.put("description", kb.getDescription());
        database.put("kb_type", kb.getKbType());
        database.put("user_id", kb.getUserId());
        database.put("file_count", kb.getFileCount());
        database.put("created_at", kb.getCreatedAt());
        database.put("updated_at", kb.getUpdatedAt());
        database.put("query_params", getStoredQueryParamsInternal(kb));
        database.put("sample_questions", getSampleQuestions(dbId, userId));

        Map<String, Object> payload = new HashMap<>();
        payload.put("message", "success");
        payload.put("database", database);
        payload.put("files", files);
        payload.put("exported_at", java.time.LocalDateTime.now());
        return payload;
    }

    @Transactional
    public void updateQueryParams(String dbId, Integer userId, Map<String, Object> params) {
        KnowledgeBase kb = findKnowledgeBase(dbId, userId);
        Map<String, Object> current = getStoredQueryParamsInternal(kb);
        current.putAll(params == null ? Collections.emptyMap() : params);
        kb.setQueryParams(writeJson(current));
        knowledgeBaseRepository.save(kb);
    }

    public Map<String, Object> getQueryParams(String dbId, Integer userId) {
        KnowledgeBase kb = findKnowledgeBase(dbId, userId);
        return getStoredQueryParamsInternal(kb);
    }

    @Transactional
    public void updateSampleQuestions(String dbId, Integer userId, List<String> questions) {
        KnowledgeBase kb = findKnowledgeBase(dbId, userId);
        kb.setSampleQuestions(writeJson(questions == null ? List.of() : questions));
        knowledgeBaseRepository.save(kb);
    }

    public List<String> getSampleQuestions(String dbId, Integer userId) {
        KnowledgeBase kb = findKnowledgeBase(dbId, userId);
        if (kb.getSampleQuestions() == null || kb.getSampleQuestions().isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(kb.getSampleQuestions(), new TypeReference<List<String>>() {});
        } catch (Exception exception) {
            log.warn("Failed to parse sample questions for dbId={}: {}", dbId, exception.getMessage());
            return List.of();
        }
    }
    
    /**
     * Update knowledge base
     */
    @Transactional
    public KBResponseDto updateKnowledgeBase(String dbId, UpdateKBRequest request) {
        KnowledgeBase kb = findKnowledgeBase(dbId, null);
        
        if (request.getName() != null) {
            // Check name uniqueness
            if (!request.getName().equals(kb.getName()) &&
                knowledgeBaseRepository.existsByNameAndUserId(request.getName(), kb.getUserId())) {
                throw new BusinessException(ErrorCode.CONFLICT, "Knowledge base with this name already exists");
            }
            kb.setName(request.getName());
        }
        
        if (request.getDescription() != null) {
            kb.setDescription(request.getDescription());
        }
        
        kb = knowledgeBaseRepository.save(kb);
        
        log.info("Knowledge base updated: dbId={}", dbId);
        
        return toDto(kb);
    }

    /**
     * Update knowledge base by user scope
     */
    @Transactional
    public KBResponseDto updateKnowledgeBase(String dbId, Integer userId, UpdateKBRequest request) {
        KnowledgeBase kb = findKnowledgeBase(dbId, userId);

        if (request.getName() != null) {
            if (!request.getName().equals(kb.getName()) &&
                knowledgeBaseRepository.existsByNameAndUserId(request.getName(), kb.getUserId())) {
                throw new BusinessException(ErrorCode.CONFLICT, "Knowledge base with this name already exists");
            }
            kb.setName(request.getName());
        }

        if (request.getDescription() != null) {
            kb.setDescription(request.getDescription());
        }

        kb = knowledgeBaseRepository.save(kb);

        log.info("Knowledge base updated: dbId={}, userId={}", dbId, userId);

        return toDto(kb);
    }
    
    /**
     * Delete knowledge base
     */
    @Transactional
    public void deleteKnowledgeBase(String dbId) {
        KnowledgeBase kb = findKnowledgeBase(dbId, null);
        milvusCollectionLifecycleService.dropCollection(kb.getDbId());

        // TODO: Delete all associated files from MinIO and file metadata
        
        knowledgeBaseRepository.delete(kb);
        
        log.info("Knowledge base deleted: dbId={}", dbId);
    }

    /**
     * Delete knowledge base by user scope
     */
    @Transactional
    public void deleteKnowledgeBase(String dbId, Integer userId) {
        KnowledgeBase kb = findKnowledgeBase(dbId, userId);
        milvusCollectionLifecycleService.dropCollection(kb.getDbId());

        knowledgeBaseRepository.delete(kb);

        log.info("Knowledge base deleted: dbId={}, userId={}", dbId, userId);
    }
    
    /**
     * Increment file count
     */
    @Transactional
    public void incrementFileCount(String dbId) {
        KnowledgeBase kb = knowledgeBaseRepository.findById(dbId)
            .orElseThrow(() -> new BusinessException(ErrorCode.KNOWLEDGE_BASE_NOT_FOUND));
        kb.setFileCount(kb.getFileCount() + 1);
        knowledgeBaseRepository.save(kb);
    }
    
    /**
     * Decrement file count
     */
    @Transactional
    public void decrementFileCount(String dbId) {
        KnowledgeBase kb = knowledgeBaseRepository.findById(dbId)
            .orElseThrow(() -> new BusinessException(ErrorCode.KNOWLEDGE_BASE_NOT_FOUND));
        kb.setFileCount(Math.max(0, kb.getFileCount() - 1));
        knowledgeBaseRepository.save(kb);
    }
    
    /**
     * Convert to DTO
     */
    private KBResponseDto toDto(KnowledgeBase kb) {
        return KBResponseDto.builder()
            .dbId(kb.getDbId())
            .name(kb.getName())
            .description(kb.getDescription())
            .kbType(kb.getKbType())
            .userId(kb.getUserId())
            .fileCount(kb.getFileCount())
            .shareConfig(getShareConfigInternal(kb))
            .additionalParams(getAdditionalParamsInternal(kb))
            .createdAt(kb.getCreatedAt())
            .updatedAt(kb.getUpdatedAt())
            .build();
    }

    private KnowledgeBase findKnowledgeBase(String dbId, Integer userId) {
        if (userId == null) {
            return knowledgeBaseRepository.findById(dbId)
                .orElseThrow(() -> new BusinessException(ErrorCode.KNOWLEDGE_BASE_NOT_FOUND));
        }

        return knowledgeBaseRepository.findByDbIdAndUserId(dbId, userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.KNOWLEDGE_BASE_NOT_FOUND));
    }

    private String normalizeKbType(String kbType) {
        if (kbType == null || kbType.trim().isEmpty()) {
            return "milvus";
        }

        String normalized = kbType.trim().toLowerCase();
        if ("milvus".equals(normalized) || "default".equals(normalized)) {
            return "milvus";
        }

        throw new BusinessException(ErrorCode.BAD_REQUEST,
            "Unsupported kbType '" + kbType + "', only 'milvus' is supported");
    }

    private String normalizeKbTypeFilter(String kbType) {
        if (kbType == null || kbType.trim().isEmpty()) {
            return null;
        }

        return normalizeKbType(kbType);
    }

    private Map<String, Object> getStoredQueryParamsInternal(KnowledgeBase kb) {
        if (kb.getQueryParams() == null || kb.getQueryParams().isBlank()) {
            return new HashMap<>();
        }
        try {
            return objectMapper.readValue(kb.getQueryParams(), new TypeReference<Map<String, Object>>() {});
        } catch (Exception exception) {
            log.warn("Failed to parse query params for dbId={}: {}", kb.getDbId(), exception.getMessage());
            return new HashMap<>();
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to serialize json payload");
        }
    }

    private Map<String, Object> getShareConfigInternal(KnowledgeBase kb) {
        if (kb.getShareConfig() == null || kb.getShareConfig().isBlank()) {
            return Map.of("is_shared", true, "accessible_departments", List.of());
        }
        try {
            return objectMapper.readValue(kb.getShareConfig(), new TypeReference<Map<String, Object>>() {});
        } catch (Exception exception) {
            return Map.of("is_shared", true, "accessible_departments", List.of());
        }
    }

    private Map<String, Object> getAdditionalParamsInternal(KnowledgeBase kb) {
        if (kb.getAdditionalParams() == null || kb.getAdditionalParams().isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(kb.getAdditionalParams(), new TypeReference<Map<String, Object>>() {});
        } catch (Exception exception) {
            return Collections.emptyMap();
        }
    }

    private boolean isAccessibleByShareConfig(KnowledgeBase kb, Integer departmentId) {
        Map<String, Object> share = getShareConfigInternal(kb);
        Object sharedFlag = share.get("is_shared");
        boolean isShared = !(sharedFlag instanceof Boolean b) || b;
        if (isShared) {
            return true;
        }
        if (departmentId == null) {
            return false;
        }

        Object depts = share.get("accessible_departments");
        if (!(depts instanceof List<?> list)) {
            return false;
        }

        for (Object dept : list) {
            if (dept != null && Objects.equals(departmentId, Integer.valueOf(dept.toString()))) {
                return true;
            }
        }
        return false;
    }
}
