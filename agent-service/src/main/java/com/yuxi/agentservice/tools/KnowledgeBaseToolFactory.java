package com.yuxi.agentservice.tools;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

import com.yuxi.api.knowledge.KnowledgeService;
import com.yuxi.api.knowledge.dto.GetKBRequest;
import com.yuxi.api.knowledge.dto.GetKBResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class KnowledgeBaseToolFactory {

    private final KnowledgeTool knowledgeTool;
    private final KnowledgeGraphTool knowledgeGraphTool;

    @DubboReference(check = false, version = "1.0.0", group = "yuxi-know")
    private KnowledgeService knowledgeService;

    public List<DynamicToolDefinition> createToolsForKnowledgeBases(List<String> kbIds) {
        List<DynamicToolDefinition> tools = new ArrayList<>();
        if (kbIds == null || kbIds.isEmpty()) {
            return tools;
        }

        for (String kbId : kbIds) {
            if (kbId == null || kbId.isBlank()) {
                continue;
            }
            KnowledgeBaseDescriptor kb = resolveKnowledgeBase(kbId.trim());
            tools.add(createSearchTool(kb));
            tools.add(createMindmapTool(kb));
        }
        return tools;
    }

    public List<DynamicToolDefinition> createToolsForKnowledgeBasesByLongIds(List<Long> kbIds) {
        if (kbIds == null || kbIds.isEmpty()) {
            return List.of();
        }
        List<String> ids = kbIds.stream().map(String::valueOf).toList();
        return createToolsForKnowledgeBases(ids);
    }

    public DynamicToolDefinition createSearchTool(KnowledgeBaseDescriptor kb) {
        String toolName = "查询知识库-" + kb.name();
        return DynamicToolDefinition.builder()
            .name(toolName)
            .description("查询知识库 " + kb.name() + "（dbId=" + kb.dbId() + "）")
            .parameters(Map.of(
                "query", "检索问题",
                "topK", "返回文档数量，默认 5"
            ))
            .executor(args -> {
                String query = String.valueOf(args.getOrDefault("query", "")).trim();
                int topK = parseIntOrDefault(args.get("topK"), 5);
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("knowledgeBaseId", kb.dbId());
                result.put("knowledgeBaseName", kb.name());
                result.putAll(knowledgeTool.search(query, kb.dbId(), topK));
                return result;
            })
            .build();
    }

    public DynamicToolDefinition createMindmapTool(KnowledgeBaseDescriptor kb) {
        String toolName = "获取思维导图-" + kb.name();
        return DynamicToolDefinition.builder()
            .name(toolName)
            .description("检索知识库 " + kb.name() + " 对应图谱/思维导图信息（dbId=" + kb.dbId() + "）")
            .parameters(Map.of(
                "query", "图谱检索问题"
            ))
            .executor(args -> {
                String query = String.valueOf(args.getOrDefault("query", "")).trim();
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("knowledgeBaseId", kb.dbId());
                result.put("knowledgeBaseName", kb.name());
                result.put("output", knowledgeGraphTool.queryGraphByKnowledgeBase(query, kb.dbId()));
                return result;
            })
            .build();
    }

    private KnowledgeBaseDescriptor resolveKnowledgeBase(String kbId) {
        if (knowledgeService == null) {
            return new KnowledgeBaseDescriptor(kbId, kbId);
        }

        try {
            GetKBRequest request = new GetKBRequest();
            request.setDbId(kbId);
            GetKBResponse response = knowledgeService.getKnowledgeBase(request);
            if (response != null && response.getStatus() != null && Integer.valueOf(200).equals(response.getStatus().getCode())) {
                String name = response.getName() == null || response.getName().isBlank()
                    ? kbId
                    : response.getName().trim();
                return new KnowledgeBaseDescriptor(kbId, name);
            }
            String statusMessage = response != null && response.getStatus() != null ? response.getStatus().getMessage() : "unknown";
            log.warn("Failed to resolve KB metadata by dbId={}, status={}", kbId, statusMessage);
            return new KnowledgeBaseDescriptor(kbId, kbId);
        } catch (Exception ex) {
            log.warn("Error resolving KB metadata by dbId={}: {}", kbId, ex.getMessage());
            return new KnowledgeBaseDescriptor(kbId, kbId);
        }
    }

    private int parseIntOrDefault(Object raw, int defaultValue) {
        if (raw == null) {
            return defaultValue;
        }
        if (raw instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(raw));
        } catch (Exception ignore) {
            return defaultValue;
        }
    }

    public record KnowledgeBaseDescriptor(String dbId, String name) {
    }
}
