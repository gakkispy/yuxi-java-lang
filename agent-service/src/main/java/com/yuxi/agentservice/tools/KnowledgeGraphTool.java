package com.yuxi.agentservice.tools;

import java.util.HashMap;
import java.util.Map;

import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.yuxi.api.graph.GraphService;
import com.yuxi.api.graph.dto.QueryGraphRequest;
import com.yuxi.api.graph.dto.QueryGraphResponse;
import com.yuxi.api.graph.dto.SemanticQueryRequest;
import com.yuxi.api.graph.dto.SemanticQueryResponse;

import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class KnowledgeGraphTool {

    @DubboReference(check = false, version = "1.0.0", group = "yuxi-know")
    private GraphService graphService;

    @Value("${agent.graph.default-id:}")
    private String defaultGraphId;

    @Tool("Query knowledge graph with natural language or graph query intent")
    public String queryGraph(String query) {
        String effectiveGraphId = defaultGraphId == null ? "" : defaultGraphId.trim();
        if (effectiveGraphId.isBlank()) {
            return "Knowledge graph query failed: graph id is not configured.";
        }
        return queryGraphByKnowledgeBase(query, effectiveGraphId);
    }

    @Tool("Find entities from knowledge graph by keyword")
    public String findEntity(String entityName) {
        String effectiveGraphId = defaultGraphId == null ? "" : defaultGraphId.trim();
        if (effectiveGraphId.isBlank()) {
            return "Entity query failed: graph id is not configured.";
        }
        return semanticQuery(effectiveGraphId, entityName, 0.9, 2, 50);
    }

    public String queryGraphByKnowledgeBase(String query, String knowledgeBaseId) {
        if (graphService == null) {
            return "Knowledge graph query failed: graph-service Dubbo reference is unavailable.";
        }
        if (knowledgeBaseId == null || knowledgeBaseId.isBlank()) {
            return "Knowledge graph query failed: knowledgeBaseId is required.";
        }

        String input = query == null ? "" : query.trim();
        if (input.isBlank()) {
            return "Knowledge graph query is empty.";
        }

        if (looksLikeCypher(input)) {
            return cypherQuery(knowledgeBaseId, input);
        }
        return semanticQuery(knowledgeBaseId, input, 0.9, 2, 100);
    }

    public Map<String, Object> getMetadata() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("id", "knowledge_graph_query");
        metadata.put("name", "knowledge_graph_query");
        metadata.put("description", "Query knowledge graph through graph-service");
        metadata.put("parameters", Map.of(
            "query", "Natural language or Cypher-like query",
            "knowledgeBaseId", "Optional knowledge base / graph id"
        ));
        return metadata;
    }

    public Map<String, Object> query(String query, String knowledgeBaseId) {
        Map<String, Object> result = new HashMap<>();
        result.put("query", query);
        result.put("knowledgeBaseId", knowledgeBaseId);
        result.put("output", queryGraphByKnowledgeBase(query, knowledgeBaseId));
        return result;
    }

    private String cypherQuery(String graphId, String cypher) {
        try {
            QueryGraphRequest request = new QueryGraphRequest();
            request.setGraphId(graphId);
            request.setCypherQuery(cypher);
            QueryGraphResponse response = graphService.queryGraph(request);
            if (response == null || response.getStatus() == null) {
                return "Knowledge graph query failed: empty response from graph-service.";
            }
            Integer code = response.getStatus().getCode();
            if (code == null || code != 200) {
                return "Knowledge graph query failed: " + response.getStatus().getMessage();
            }
            String result = response.getResult();
            return (result == null || result.isBlank()) ? "Knowledge graph query succeeded, but no data returned." : result;
        } catch (Exception exception) {
            log.error("Error querying graph by cypher, graphId={}", graphId, exception);
            return "Knowledge graph query failed: " + exception.getMessage();
        }
    }

    private String semanticQuery(String graphId, String keyword, double threshold, int hops, int maxNodes) {
        try {
            SemanticQueryRequest request = new SemanticQueryRequest();
            request.setGraphId(graphId);
            request.setKeyword(keyword);
            request.setThreshold(threshold);
            request.setHops(hops);
            request.setMaxNodes(maxNodes);

            SemanticQueryResponse response = graphService.semanticQuery(request);
            if (response == null || response.getStatus() == null) {
                return "Knowledge graph semantic query failed: empty response from graph-service.";
            }
            Integer code = response.getStatus().getCode();
            if (code == null || code != 200) {
                return "Knowledge graph semantic query failed: " + response.getStatus().getMessage();
            }
            String result = response.getResult();
            return (result == null || result.isBlank()) ? "Knowledge graph semantic query succeeded, but no data returned." : result;
        } catch (Exception exception) {
            log.error("Error semantic querying graph, graphId={}, keyword={}", graphId, keyword, exception);
            return "Knowledge graph semantic query failed: " + exception.getMessage();
        }
    }

    private boolean looksLikeCypher(String queryText) {
        String normalized = queryText.toLowerCase();
        return normalized.startsWith("match")
            || normalized.startsWith("call")
            || normalized.startsWith("with")
            || normalized.startsWith("return")
            || normalized.startsWith("unwind");
    }
}
