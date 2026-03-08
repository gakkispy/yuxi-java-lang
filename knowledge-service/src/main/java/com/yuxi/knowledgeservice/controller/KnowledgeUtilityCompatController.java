package com.yuxi.knowledgeservice.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.yuxi.common.dto.Result;
import com.yuxi.knowledgeservice.dto.KBResponseDto;
import com.yuxi.knowledgeservice.service.DocumentFileService;
import com.yuxi.knowledgeservice.service.KnowledgeBaseService;
import com.yuxi.knowledgeservice.service.KnowledgeQueryCompatService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeUtilityCompatController {

    private final DocumentFileService documentFileService;
    private final KnowledgeBaseService knowledgeBaseService;
    private final KnowledgeQueryCompatService knowledgeQueryCompatService;

    @PostMapping("/files/fetch-url")
    public Result<Map<String, Object>> fetchUrl(
            @RequestHeader("x-user-id") Integer userId,
            @RequestBody Map<String, Object> body) {
        String url = body.get("url") == null ? "" : body.get("url").toString();
        String dbId = body.get("db_id") == null ? null : body.get("db_id").toString();
        return Result.success(documentFileService.fetchUrlToDocument(url, dbId, userId));
    }

    @GetMapping("/files/supported-types")
    public Result<Map<String, Object>> getSupportedTypes() {
        return Result.success(Map.of(
            "message", "success",
            "file_types", documentFileService.getSupportedFileTypes()
        ));
    }

    @PostMapping("/files/markdown")
    public Result<Map<String, Object>> parseMarkdown(
            @RequestHeader("x-user-id") Integer userId,
            @RequestParam("file") MultipartFile file) {
        return Result.success(documentFileService.renderMarkdown(file));
    }

    @GetMapping("/embedding-models/{modelId}/status")
    public Result<Map<String, Object>> embeddingModelStatus(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String modelId) {
        return Result.success(Map.of(
            "status", knowledgeQueryCompatService.getEmbeddingModelStatus(modelId),
            "message", "success"
        ));
    }

    @GetMapping("/embedding-models/status")
    public Result<Map<String, Object>> allEmbeddingModelsStatus(
            @RequestHeader("x-user-id") Integer userId) {
        return Result.success(Map.of(
            "status", knowledgeQueryCompatService.getAllEmbeddingModelsStatus(),
            "message", "success"
        ));
    }

    @PostMapping("/generate-description")
    public Result<Map<String, Object>> generateDescription(
            @RequestHeader("x-user-id") Integer userId,
            @RequestBody Map<String, Object> body) {
        String name = body.get("name") == null ? "" : body.get("name").toString();
        String currentDescription = body.get("current_description") == null ? "" : body.get("current_description").toString();
        @SuppressWarnings("unchecked")
        List<String> fileList = body.get("file_list") instanceof List<?> list
            ? (List<String>) list.stream().map(String::valueOf).toList()
            : List.of();

        String generated;
        if (!currentDescription.isBlank()) {
            generated = currentDescription;
        } else {
            String filesHint = fileList.isEmpty() ? "" : "，包含 " + Math.min(fileList.size(), 20) + " 个文件";
            generated = "知识库“" + name + "”用于提供与该业务域相关的检索问答能力" + filesHint + "。适合回答该领域事实、流程与文档说明类问题。";
        }

        return Result.success(Map.of(
            "message", "success",
            "description", generated
        ));
    }

    @GetMapping("/databases/{dbId}/_describe")
    public Result<Map<String, Object>> describeDatabase(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId) {
        KBResponseDto kb = knowledgeBaseService.getKnowledgeBase(dbId, userId);
        return Result.success(Map.of(
            "db_id", kb.getDbId(),
            "name", kb.getName(),
            "description", kb.getDescription(),
            "message", "success"
        ));
    }
}
