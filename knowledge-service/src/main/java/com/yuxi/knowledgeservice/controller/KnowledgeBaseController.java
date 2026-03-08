package com.yuxi.knowledgeservice.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
import com.yuxi.knowledgeservice.dto.CreateKBRequest;
import com.yuxi.knowledgeservice.dto.KBResponseDto;
import com.yuxi.knowledgeservice.dto.UpdateKBRequest;
import com.yuxi.knowledgeservice.service.KnowledgeBaseService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Knowledge Base REST Controller
 */
@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeBaseController {
    
    private final KnowledgeBaseService knowledgeBaseService;
    
    /**
     * Create knowledge base
     */
    @PostMapping("/create")
    public Result<KBResponseDto> createKnowledgeBase(
            @RequestHeader("x-user-id") Integer userId,
            @Valid @RequestBody CreateKBRequest request) {
        request.setUserId(userId);
        KBResponseDto kb = knowledgeBaseService.createKnowledgeBase(request);
        return Result.success(kb);
    }
    
    /**
     * List knowledge bases
     */
    @GetMapping("/list")
    public Result<PageResponse<KBResponseDto>> listKnowledgeBases(
            @RequestHeader("x-user-id") Integer userId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String kbType) {
        
        PageRequest pageRequest = PageRequest.builder()
                .page(page)
                .pageSize(pageSize)
                .build();
        PageResponse<KBResponseDto> response = knowledgeBaseService.listKnowledgeBases(
            pageRequest, userId, kbType);
        return Result.success(response);
    }
    
    /**
     * Get knowledge base
     */
    @GetMapping("/{dbId}")
    public Result<KBResponseDto> getKnowledgeBase(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId) {
        KBResponseDto kb = knowledgeBaseService.getKnowledgeBase(dbId, userId);
        return Result.success(kb);
    }
    
    /**
     * Update knowledge base
     */
    @PutMapping("/{dbId}")
    public Result<KBResponseDto> updateKnowledgeBase(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @Valid @RequestBody UpdateKBRequest request) {
        KBResponseDto kb = knowledgeBaseService.updateKnowledgeBase(dbId, userId, request);
        return Result.success(kb);
    }
    
    /**
     * Delete knowledge base
     */
    @DeleteMapping("/{dbId}")
    public Result<Void> deleteKnowledgeBase(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId) {
        knowledgeBaseService.deleteKnowledgeBase(dbId, userId);
        return Result.success();
    }

    /**
     * Python-compatible: list databases
     */
    @GetMapping("/databases")
    public Result<Map<String, Object>> listDatabasesCompat(
            @RequestHeader("x-user-id") Integer userId,
            @RequestParam(required = false, name = "kb_type") String kbType) {
        List<KBResponseDto> kbs = knowledgeBaseService.listKnowledgeBases(userId, kbType);
        return Result.success(Map.of("databases", kbs));
    }

    /**
     * Python-compatible: create database
     */
    @PostMapping("/databases")
    public Result<KBResponseDto> createDatabaseCompat(
            @RequestHeader("x-user-id") Integer userId,
            @RequestBody Map<String, Object> body) {
        CreateKBRequest request = new CreateKBRequest();
        request.setUserId(userId);
        request.setName(stringOrDefault(body.get("database_name"), ""));
        request.setDescription(stringOrDefault(body.get("description"), ""));

        String kbType = stringOrDefault(body.get("kb_type"), "milvus");
        request.setKbType(kbType);

        KBResponseDto created = knowledgeBaseService.createKnowledgeBase(request);

        Map<String, Object> shareConfig = body.get("share_config") instanceof Map<?, ?> rawShare
            ? castToStringObjectMap(rawShare)
            : null;
        Map<String, Object> additionalParams = body.get("additional_params") instanceof Map<?, ?> rawAdditional
            ? castToStringObjectMap(rawAdditional)
            : null;
        if (shareConfig != null || additionalParams != null) {
            knowledgeBaseService.updateCompatibilityConfig(created.getDbId(), userId, shareConfig, additionalParams);
            created = knowledgeBaseService.getKnowledgeBase(created.getDbId(), userId);
        }
        return Result.success(created);
    }

    /**
     * Python-compatible: accessible databases
     */
    @GetMapping("/databases/accessible")
    public Result<Map<String, Object>> listAccessibleDatabasesCompat(
            @RequestHeader("x-user-id") Integer userId,
            @RequestHeader(value = "x-user-role", required = false) String userRole,
            @RequestHeader(value = "x-department-id", required = false) Integer departmentId) {
        List<KBResponseDto> kbs = knowledgeBaseService.listAccessibleKnowledgeBases(userId, userRole, departmentId);
        List<Map<String, Object>> databases = kbs.stream()
            .map(kb -> {
                Map<String, Object> item = new HashMap<>();
                item.put("name", kb.getName());
                item.put("db_id", kb.getDbId());
                item.put("description", kb.getDescription());
                return item;
            })
            .toList();

        return Result.success(Map.of("databases", databases));
    }

    /**
     * Python-compatible: get database detail
     */
    @GetMapping("/databases/{dbId}")
    public Result<KBResponseDto> getDatabaseCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId) {
        return Result.success(knowledgeBaseService.getKnowledgeBase(dbId, userId));
    }

    /**
     * Python-compatible: update database
     */
    @PutMapping("/databases/{dbId}")
    public Result<Map<String, Object>> updateDatabaseCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @RequestBody Map<String, Object> body) {
        UpdateKBRequest request = new UpdateKBRequest();
        request.setName(stringOrNull(body.get("name")));
        request.setDescription(stringOrNull(body.get("description")));

        KBResponseDto updated = knowledgeBaseService.updateKnowledgeBase(dbId, userId, request);
        return Result.success(Map.of(
            "message", "更新成功",
            "database", updated
        ));
    }

    /**
     * Python-compatible: delete database
     */
    @DeleteMapping("/databases/{dbId}")
    public Result<Map<String, String>> deleteDatabaseCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId) {
        knowledgeBaseService.deleteKnowledgeBase(dbId, userId);
        return Result.success(Map.of("message", "删除成功"));
    }

    @GetMapping("/databases/{dbId}/export")
    public Result<Map<String, Object>> exportDatabaseCompat(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId) {
        return Result.success(knowledgeBaseService.exportKnowledgeBase(dbId, userId));
    }

    /**
     * Python-compatible: kb types
     */
    @GetMapping("/types")
    public Result<Map<String, Object>> getKnowledgeBaseTypesCompat() {
        return Result.success(Map.of(
            "kb_types", List.of("milvus"),
            "message", "success"
        ));
    }

    /**
     * Python-compatible: statistics
     */
    @GetMapping("/stats")
    public Result<Map<String, Object>> getKnowledgeBaseStatsCompat(
            @RequestHeader("x-user-id") Integer userId) {
        Map<String, Object> stats = knowledgeBaseService.getStatistics(userId);
        return Result.success(Map.of(
            "stats", stats,
            "message", "success"
        ));
    }

    private String stringOrDefault(Object value, String defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        String text = value.toString().trim();
        return text.isEmpty() ? defaultValue : text;
    }

    private String stringOrNull(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString().trim();
        return text.isEmpty() ? null : text;
    }

    private Map<String, Object> castToStringObjectMap(Map<?, ?> rawMap) {
        Map<String, Object> result = new HashMap<>();
        for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
            if (entry.getKey() != null) {
                result.put(entry.getKey().toString(), entry.getValue());
            }
        }
        return result;
    }
}
