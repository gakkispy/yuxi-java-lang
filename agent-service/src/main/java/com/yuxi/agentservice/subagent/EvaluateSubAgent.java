package com.yuxi.agentservice.subagent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.yuxi.agentservice.service.LLMService;
import com.yuxi.agentservice.state.ChatbotState;
import com.yuxi.agentservice.state.SubAgentState;

import dev.langchain4j.data.message.UserMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Evaluate SubAgent - Analysis → Score → Report workflow
 * 
 * Based on agent-service-rebuild-plan.md Week 8-9 deliverable
 * Evaluates and scores content/responses using LangGraph4j StateGraph
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EvaluateSubAgent implements SubAgentExecutor {

    private static final String TASK_TYPE = "evaluate";

    private final LLMService llmService;

    @Override
    public String getSubAgentId() {
        return "evaluate";
    }

    @Override
    public boolean supports(String taskType) {
        return taskType != null && TASK_TYPE.equalsIgnoreCase(taskType.trim());
    }

    @Override
    public SubAgentState execute(SubAgentState request, ChatbotState parentState) {
        String content = request != null ? request.getInput() : null;
        Map<String, Object> criteria = request != null && request.getMetadata() != null
            ? request.getMetadata()
            : new HashMap<>();
        Map<String, Object> result = execute(content, criteria, parentState);

        SubAgentState response = request != null ? request : new SubAgentState();
        response.setTaskType(TASK_TYPE);
        response.setOutput(result);
        response.setError(null);
        return response;
    }
    
    /**
     * Execute evaluation workflow
     * 
     * @param content Content to evaluate
     * @param criteria Evaluation criteria
     * @param state Parent agent state
     * @return Evaluation results
     */
    public Map<String, Object> execute(String content, Map<String, Object> criteria, ChatbotState state) {
        log.info("Executing evaluate sub-agent for content length: {}", 
            content != null ? content.length() : 0);

        Map<String, Object> safeCriteria = criteria != null ? criteria : new HashMap<>();
        Map<String, Object> analysis = analyzeNode(content, safeCriteria);
        Map<String, Object> score = scoreNode(analysis, safeCriteria);
        Map<String, Object> report = reportNode(content, analysis, score, safeCriteria);

        Map<String, Object> result = new HashMap<>();
        result.put("content", content);
        result.put("criteria", safeCriteria);
        result.put("analysis", analysis);
        result.put("scores", score);
        result.put("report", report);
        result.put("completed", true);
        
        return result;
    }
    
    /**
     * Analyze node - Analyze content
     */
    private Map<String, Object> analyzeNode(String content, Map<String, Object> criteria) {
        log.debug("Analyzing content");

        String safeContent = content == null ? "" : content;
        int length = safeContent.length();
        int sentenceCount = countSentences(safeContent);
        int keywordCoverage = estimateKeywordCoverage(safeContent, criteria);

        List<String> strengths = new ArrayList<>();
        List<String> weaknesses = new ArrayList<>();
        if (length >= 300) {
            strengths.add("内容信息量较充分");
        } else {
            weaknesses.add("内容偏短，论据可能不足");
        }
        if (sentenceCount >= 4) {
            strengths.add("结构相对完整");
        } else {
            weaknesses.add("结构较简略，建议分点阐述");
        }
        if (keywordCoverage >= 50) {
            strengths.add("与评估关键词有较好对齐");
        } else {
            weaknesses.add("与评估关键词对齐不足");
        }

        String summary;
        try {
            String prompt = "请对以下内容做简洁评估摘要（中文，60字以内）：\n" + safeContent;
            summary = llmService.generate(List.of(UserMessage.from(prompt)), null, null);
        } catch (Exception ex) {
            log.warn("Analyze LLM fallback triggered: {}", ex.getMessage());
            summary = "内容已完成基础评估，建议补充细节与证据提升可用性。";
        }

        Map<String, Object> analysis = new HashMap<>();
        analysis.put("summary", summary);
        analysis.put("key_points", extractKeyPoints(safeContent));
        analysis.put("strengths", strengths);
        analysis.put("weaknesses", weaknesses);
        analysis.put("length", length);
        analysis.put("sentenceCount", sentenceCount);
        analysis.put("keywordCoverage", keywordCoverage);
        
        return analysis;
    }
    
    /**
     * Score node - Generate scores based on criteria
     */
    private Map<String, Object> scoreNode(Map<String, Object> analysis, Map<String, Object> criteria) {
        log.debug("Scoring based on criteria");

        int length = asInt(analysis.get("length"));
        int sentenceCount = asInt(analysis.get("sentenceCount"));
        int keywordCoverage = asInt(analysis.get("keywordCoverage"));

        double completeness = clamp01(Math.min(1.0, (length / 800.0)));
        double clarity = clamp01(Math.min(1.0, sentenceCount / 8.0));
        double relevance = clamp01(keywordCoverage / 100.0);
        double accuracy = clamp01((completeness * 0.4) + (relevance * 0.6));

        Map<String, Double> dimensions = new LinkedHashMap<>();
        dimensions.put("completeness", round2(completeness));
        dimensions.put("clarity", round2(clarity));
        dimensions.put("relevance", round2(relevance));
        dimensions.put("accuracy", round2(accuracy));

        Map<String, Double> weights = resolveWeights(criteria);
        double overallScore = round2(
            (dimensions.get("completeness") * weights.get("completeness"))
                + (dimensions.get("clarity") * weights.get("clarity"))
                + (dimensions.get("relevance") * weights.get("relevance"))
                + (dimensions.get("accuracy") * weights.get("accuracy"))
        );

        Map<String, Object> scores = new LinkedHashMap<>();
        scores.put("overallScore", overallScore);
        scores.put("dimensions", dimensions);
        scores.put("weights", weights);
        scores.put("summary", buildScoreSummary(overallScore, dimensions));
        
        return scores;
    }
    
    /**
     * Report node - Create evaluation report
     */
    private Map<String, Object> reportNode(
            String content,
            Map<String, Object> analysis,
            Map<String, Object> scores,
            Map<String, Object> criteria) {
        log.debug("Creating evaluation report");

        String reportSummary;
        try {
            String prompt = "基于以下评估结果生成简洁结论（中文，100字以内）：\n"
                + "内容：" + (content == null ? "" : content) + "\n"
                + "分析：" + analysis + "\n"
                + "评分：" + scores + "\n"
                + "标准：" + criteria;
            reportSummary = llmService.generate(List.of(UserMessage.from(prompt)), null, null);
        } catch (Exception ex) {
            log.warn("Report LLM fallback triggered: {}", ex.getMessage());
            reportSummary = String.valueOf(scores.getOrDefault("summary", "评估完成，建议按低分维度优先优化。"));
        }

        Map<String, Object> report = new HashMap<>();
        report.put("summary", reportSummary);
        report.put("recommendations", buildRecommendations(scores));
        report.put("overallScore", scores.get("overallScore"));
        report.put("dimensions", scores.get("dimensions"));
        report.put("timestamp", System.currentTimeMillis());
        
        return report;
    }

    private int countSentences(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        String[] parts = text.split("[。！？!?\\n]");
        int count = 0;
        for (String part : parts) {
            if (!part.isBlank()) {
                count++;
            }
        }
        return count;
    }

    private int estimateKeywordCoverage(String text, Map<String, Object> criteria) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        Object raw = criteria.get("keywords");
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            return 60;
        }
        int hit = 0;
        int total = 0;
        String lower = text.toLowerCase();
        for (Object item : list) {
            if (item == null) {
                continue;
            }
            String keyword = String.valueOf(item).trim().toLowerCase();
            if (keyword.isEmpty()) {
                continue;
            }
            total++;
            if (lower.contains(keyword)) {
                hit++;
            }
        }
        if (total == 0) {
            return 60;
        }
        return (int) Math.round((hit * 100.0) / total);
    }

    private List<String> extractKeyPoints(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String[] parts = text.split("[。！？!?\\n]");
        List<String> keyPoints = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                keyPoints.add(trimmed.length() > 40 ? trimmed.substring(0, 40) + "..." : trimmed);
            }
            if (keyPoints.size() >= 3) {
                break;
            }
        }
        return keyPoints;
    }

    private Map<String, Double> resolveWeights(Map<String, Object> criteria) {
        Map<String, Double> defaults = new LinkedHashMap<>();
        defaults.put("completeness", 0.25);
        defaults.put("clarity", 0.25);
        defaults.put("relevance", 0.30);
        defaults.put("accuracy", 0.20);

        Object raw = criteria.get("weights");
        if (!(raw instanceof Map<?, ?> rawMap)) {
            return defaults;
        }

        Map<String, Double> weights = new LinkedHashMap<>();
        double sum = 0.0;
        for (String key : defaults.keySet()) {
            Object value = rawMap.get(key);
            double weight = value instanceof Number number ? number.doubleValue() : defaults.get(key);
            weight = Math.max(0.0, weight);
            weights.put(key, weight);
            sum += weight;
        }

        if (sum <= 0.0) {
            return defaults;
        }

        Map<String, Double> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, Double> entry : weights.entrySet()) {
            normalized.put(entry.getKey(), round2(entry.getValue() / sum));
        }
        return normalized;
    }

    private String buildScoreSummary(double overall, Map<String, Double> dimensions) {
        return String.format(
            "overallScore=%.2f, completeness=%.2f, clarity=%.2f, relevance=%.2f, accuracy=%.2f",
            overall,
            dimensions.getOrDefault("completeness", 0.0),
            dimensions.getOrDefault("clarity", 0.0),
            dimensions.getOrDefault("relevance", 0.0),
            dimensions.getOrDefault("accuracy", 0.0)
        );
    }

    private List<String> buildRecommendations(Map<String, Object> scores) {
        List<String> recs = new ArrayList<>();
        Object raw = scores.get("dimensions");
        if (!(raw instanceof Map<?, ?> dimensions)) {
            return List.of("建议补充证据并提升结构化表达。");
        }

        for (Map.Entry<?, ?> entry : dimensions.entrySet()) {
            String key = String.valueOf(entry.getKey());
            double value = entry.getValue() instanceof Number n ? n.doubleValue() : 0.0;
            if (value < 0.6) {
                recs.add("优先提升 " + key + " 维度（当前偏低）。");
            }
        }

        if (recs.isEmpty()) {
            recs.add("整体质量较好，可继续补充高置信度来源和边界说明。");
        }
        return recs;
    }

    private int asInt(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        return 0;
    }

    private double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
