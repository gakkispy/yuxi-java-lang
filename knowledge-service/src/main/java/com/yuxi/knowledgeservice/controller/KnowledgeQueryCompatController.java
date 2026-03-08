package com.yuxi.knowledgeservice.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.common.dto.Result;
import com.yuxi.knowledgeservice.service.KnowledgeQueryCompatService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeQueryCompatController {

    private final KnowledgeQueryCompatService knowledgeQueryCompatService;

    @PostMapping("/databases/{dbId}/query")
    public Result<Map<String, Object>> queryKnowledgeBase(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @RequestBody Map<String, Object> body) {
        String query = body.get("query") == null ? "" : body.get("query").toString();
        Map<String, Object> meta = body.get("meta") instanceof Map<?, ?> map
            ? castToStringObjectMap(map)
            : new HashMap<>();

        Map<String, Object> result = knowledgeQueryCompatService.query(dbId, userId, query, meta);
        return Result.success(Map.of("result", result, "status", "success"));
    }

    @PostMapping("/databases/{dbId}/query-test")
    public Result<Map<String, Object>> queryKnowledgeBaseTest(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @RequestBody Map<String, Object> body) {
        String query = body.get("query") == null ? "" : body.get("query").toString();
        Map<String, Object> meta = body.get("meta") instanceof Map<?, ?> map
            ? castToStringObjectMap(map)
            : new HashMap<>();
        return Result.success(knowledgeQueryCompatService.query(dbId, userId, query, meta));
    }

    @PutMapping("/databases/{dbId}/query-params")
    public Result<Map<String, String>> updateQueryParams(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @RequestBody Map<String, Object> params) {
        knowledgeQueryCompatService.updateQueryParams(dbId, userId, params);
        return Result.success(Map.of("message", "success"));
    }

    @GetMapping("/databases/{dbId}/query-params")
    public Result<Map<String, Object>> getQueryParams(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId) {
        Map<String, Object> params = knowledgeQueryCompatService.getQueryParams(dbId, userId);
        return Result.success(Map.of("params", params, "message", "success"));
    }

    @PostMapping("/databases/{dbId}/sample-questions")
    public Result<Map<String, Object>> generateSampleQuestions(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId,
            @RequestBody(required = false) Map<String, Object> body) {
        int count = 10;
        if (body != null && body.get("count") instanceof Number number) {
            count = Math.max(1, Math.min(30, number.intValue()));
        }

        List<String> questions = knowledgeQueryCompatService.generateSampleQuestions(dbId, userId, count);
        return Result.success(Map.of(
            "message", "success",
            "questions", questions,
            "count", questions.size(),
            "db_id", dbId
        ));
    }

    @GetMapping("/databases/{dbId}/sample-questions")
    public Result<Map<String, Object>> getSampleQuestions(
            @RequestHeader("x-user-id") Integer userId,
            @PathVariable String dbId) {
        List<String> questions = knowledgeQueryCompatService.getSampleQuestions(dbId, userId);
        return Result.success(Map.of(
            "message", "success",
            "questions", questions,
            "count", questions.size(),
            "db_id", dbId
        ));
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
