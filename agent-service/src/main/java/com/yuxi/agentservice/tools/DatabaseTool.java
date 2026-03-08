package com.yuxi.agentservice.tools;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.yuxi.api.graph.GraphService;
import com.yuxi.api.graph.dto.QueryGraphRequest;
import com.yuxi.api.graph.dto.QueryGraphResponse;
import com.yuxi.api.graph.dto.SemanticQueryRequest;
import com.yuxi.api.graph.dto.SemanticQueryResponse;

import dev.langchain4j.agent.tool.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Database Tool - Query Neo4j graph database
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DatabaseTool {

    private static final Pattern GRAPH_ID_PATTERN = Pattern.compile("^\\s*graph_id\\s*[:=]\\s*([a-zA-Z0-9_-]+)\\s*[;,]\\s*(.*)$", Pattern.CASE_INSENSITIVE);

    @DubboReference(check = false, version = "1.0.0", group = "yuxi-know")
    private GraphService graphService;

    @Value("${agent.graph.default-id:}")
    private String defaultGraphId;
    
    /**
     * Query Neo4j graph database using Cypher
     * 
     * @param naturalLanguageQuery Natural language description of what to query
     * @return Query results formatted as text
     */
    @Tool("Query the knowledge graph database. Use this to find relationships between entities, explore connections, or run graph queries.")
    public String queryGraph(String naturalLanguageQuery) {
        log.info("DatabaseTool.queryGraph: query={}", naturalLanguageQuery);

        String queryText = naturalLanguageQuery == null ? "" : naturalLanguageQuery.trim();
        if (queryText.isBlank()) {
            return "Graph query is empty.";
        }

        QueryInput input = parseQueryInput(queryText);
        if (input.graphId().isBlank()) {
            return "Graph query failed: graph_id is required. Set agent.graph.default-id or pass prefix like 'graph_id=<id>; ...'.";
        }

        String cypher = looksLikeCypher(input.queryText())
            ? input.queryText()
            : null;

        if (cypher != null) {
            return executeQuery(input.graphId(), cypher);
        }

        return executeSemanticQuery(input.graphId(), input.queryText(), 0.9, 2, 100);
    }
    
    /**
     * Get entities by name or type
     * 
     * @param entityName Entity name to search for
     * @return Entity information
     */
    @Tool("Find specific entities in the knowledge graph by name.")
    public String findEntity(String entityName) {
        log.info("DatabaseTool.findEntity: name={}", entityName);

        String keyword = entityName == null ? "" : entityName.trim();
        if (keyword.isBlank()) {
            return "Entity name is empty.";
        }

        if (defaultGraphId == null || defaultGraphId.isBlank()) {
            return "Entity search failed: agent.graph.default-id is not configured.";
        }

        String escaped = escapeSingleQuote(keyword.toLowerCase());
        String cypher = "MATCH (n) "
            + "WHERE toLower(coalesce(n.name, '')) CONTAINS '" + escaped + "' "
            + "OR toLower(coalesce(n.title, '')) CONTAINS '" + escaped + "' "
            + "RETURN n LIMIT 20";

        return executeSemanticQuery(defaultGraphId.trim(), keyword, 0.9, 2, 50);
    }

    public Map<String, Object> getMetadata() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("id", "database_query");
        metadata.put("name", "database_query");
        metadata.put("description", "Query graph database with natural language");
        metadata.put("parameters", Map.of(
            "query", "Natural language query",
            "maxRows", "Maximum rows to return"
        ));
        return metadata;
    }

    public Map<String, Object> query(String query, int maxRows) {
        Map<String, Object> result = new HashMap<>();
        result.put("query", query);
        result.put("maxRows", maxRows);
        result.put("output", queryGraph(query));
        return result;
    }

    private String executeQuery(String graphId, String cypher) {
        if (graphService == null) {
            return "Graph query failed: graph-service Dubbo reference is unavailable.";
        }

        try {
            QueryGraphRequest request = new QueryGraphRequest();
            request.setGraphId(graphId);
            request.setCypherQuery(cypher);

            QueryGraphResponse response = graphService.queryGraph(request);
            if (response == null || response.getStatus() == null) {
                return "Graph query failed: empty response from graph-service.";
            }

            Integer code = response.getStatus().getCode();
            if (code == null || code != 200) {
                return "Graph query failed: " + response.getStatus().getMessage();
            }

            String result = response.getResult();
            return (result == null || result.isBlank()) ? "Graph query succeeded, but no data returned." : result;
        } catch (Exception exception) {
            log.error("Error querying graph database, graphId={}, cypher={}", graphId, cypher, exception);
            return "Graph query failed: " + exception.getMessage();
        }
    }

    private QueryInput parseQueryInput(String rawQuery) {
        String graphId = defaultGraphId == null ? "" : defaultGraphId.trim();
        String queryText = rawQuery;

        Matcher matcher = GRAPH_ID_PATTERN.matcher(rawQuery);
        if (matcher.matches()) {
            graphId = matcher.group(1) == null ? graphId : matcher.group(1).trim();
            queryText = matcher.group(2) == null ? "" : matcher.group(2).trim();
        }

        return new QueryInput(graphId, queryText);
    }

    private String executeSemanticQuery(String graphId, String keyword, double threshold, int hops, int maxNodes) {
        if (graphService == null) {
            return "Graph semantic query failed: graph-service Dubbo reference is unavailable.";
        }

        try {
            SemanticQueryRequest request = new SemanticQueryRequest();
            request.setGraphId(graphId);
            request.setKeyword(keyword);
            request.setThreshold(threshold);
            request.setHops(hops);
            request.setMaxNodes(maxNodes);

            SemanticQueryResponse response = graphService.semanticQuery(request);
            if (response == null || response.getStatus() == null) {
                return "Graph semantic query failed: empty response from graph-service.";
            }

            Integer code = response.getStatus().getCode();
            if (code == null || code != 200) {
                return "Graph semantic query failed: " + response.getStatus().getMessage();
            }

            String result = response.getResult();
            return (result == null || result.isBlank()) ? "Graph semantic query succeeded, but no data returned." : result;
        } catch (Exception exception) {
            log.error("Error semantic querying graph database, graphId={}, keyword={}", graphId, keyword, exception);
            return "Graph semantic query failed: " + exception.getMessage();
        }
    }

    private boolean looksLikeCypher(String queryText) {
        if (queryText == null) {
            return false;
        }
        String normalized = queryText.trim().toLowerCase();
        return normalized.startsWith("match")
            || normalized.startsWith("call")
            || normalized.startsWith("with")
            || normalized.startsWith("return")
            || normalized.startsWith("unwind");
    }

    private String buildKeywordCypher(String queryText) {
        String escaped = escapeSingleQuote(queryText.toLowerCase());
        return "MATCH (n) "
            + "WHERE toLower(coalesce(n.name, '')) CONTAINS '" + escaped + "' "
            + "OR toLower(coalesce(n.title, '')) CONTAINS '" + escaped + "' "
            + "OR toLower(coalesce(n.description, '')) CONTAINS '" + escaped + "' "
            + "RETURN n LIMIT 25";
    }

    private String escapeSingleQuote(String value) {
        return value == null ? "" : value.replace("'", "\\'");
    }

    private record QueryInput(String graphId, String queryText) {
    }
}
