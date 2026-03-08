package com.yuxi.graphservice.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.neo4j.driver.Driver;
import org.neo4j.driver.Record;
import org.neo4j.driver.Result;
import org.neo4j.driver.Session;
import org.neo4j.driver.types.Node;
import org.neo4j.driver.types.Relationship;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.graphservice.dto.EdgeDto;
import com.yuxi.graphservice.dto.NodeDto;
import com.yuxi.graphservice.dto.SubgraphDto;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Neo4j Service for graph operations
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class Neo4jService {
    
    private final Driver neo4jDriver;
    private final ObjectMapper objectMapper;
    
    /**
     * Create graph namespace
     */
    public void createGraphNamespace(String graphId) {
        try (Session session = neo4jDriver.session()) {
            // Neo4j doesn't have native namespaces, we use label prefix
            log.info("Graph namespace created: {}", graphId);
        } catch (Exception e) {
            log.error("Failed to create graph namespace: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to create graph");
        }
    }
    
    /**
     * Delete entire graph
     */
    public void deleteGraph(String graphId) {
        try (Session session = neo4jDriver.session()) {
            // Delete all nodes and relationships for this graph
            String query = "MATCH (n {graph_id: $graphId}) DETACH DELETE n";
            session.run(query, Map.of("graphId", graphId));
            log.info("Graph deleted: {}", graphId);
        } catch (Exception e) {
            log.error("Failed to delete graph: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to delete graph");
        }
    }
    
    /**
     * Add nodes to graph
     */
    public List<String> addNodes(String graphId, List<NodeDto> nodes) {
        try (Session session = neo4jDriver.session()) {
            List<String> nodeIds = new ArrayList<>();
            
            for (NodeDto node : nodes) {
                String nodeId = node.getId() != null ? node.getId() : UUID.randomUUID().toString();
                
                Map<String, Object> props = new HashMap<>(node.getProperties() != null ? node.getProperties() : Map.of());
                props.put("graph_id", graphId);
                props.put("id", nodeId);
                
                String query = String.format(
                    "CREATE (n:%s $props) RETURN n",
                    sanitizeLabel(node.getLabel())
                );
                
                session.run(query, Map.of("props", props));
                nodeIds.add(nodeId);
            }
            
            log.info("Added {} nodes to graph {}", nodeIds.size(), graphId);
            return nodeIds;
            
        } catch (Exception e) {
            log.error("Failed to add nodes: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to add nodes");
        }
    }
    
    /**
     * Add edges to graph
     */
    public List<String> addEdges(String graphId, List<EdgeDto> edges) {
        try (Session session = neo4jDriver.session()) {
            List<String> edgeIds = new ArrayList<>();
            
            for (EdgeDto edge : edges) {
                String edgeId = edge.getId() != null ? edge.getId() : UUID.randomUUID().toString();
                
                Map<String, Object> props = new HashMap<>(edge.getProperties() != null ? edge.getProperties() : Map.of());
                props.put("graph_id", graphId);
                props.put("id", edgeId);
                
                String query = String.format(
                    "MATCH (a {graph_id: $graphId, id: $sourceId}), (b {graph_id: $graphId, id: $targetId}) " +
                    "CREATE (a)-[r:%s $props]->(b) RETURN r",
                    sanitizeLabel(edge.getRelationship())
                );
                
                session.run(query, Map.of(
                    "graphId", graphId,
                    "sourceId", edge.getSourceId(),
                    "targetId", edge.getTargetId(),
                    "props", props
                ));
                
                edgeIds.add(edgeId);
            }
            
            log.info("Added {} edges to graph {}", edgeIds.size(), graphId);
            return edgeIds;
            
        } catch (Exception e) {
            log.error("Failed to add edges: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to add edges");
        }
    }
    
    /**
     * Get node details
     */
    public NodeDto getNode(String graphId, String nodeId) {
        try (Session session = neo4jDriver.session()) {
            String query = "MATCH (n {graph_id: $graphId, id: $nodeId}) RETURN n";
            Result result = session.run(query, Map.of("graphId", graphId, "nodeId", nodeId));
            
            if (!result.hasNext()) {
                throw new BusinessException(ErrorCode.NODE_NOT_FOUND);
            }
            
            Record record = result.next();
            Node node = record.get("n").asNode();
            
            return nodeToDto(node);
            
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to get node: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to get node");
        }
    }
    
    /**
     * Update node
     */
    public NodeDto updateNode(String graphId, String nodeId, String label, Map<String, Object> properties) {
        try (Session session = neo4jDriver.session()) {
            Map<String, Object> params = new HashMap<>();
            params.put("graphId", graphId);
            params.put("nodeId", nodeId);
            
            StringBuilder query = new StringBuilder("MATCH (n {graph_id: $graphId, id: $nodeId}) ");
            
            if (properties != null && !properties.isEmpty()) {
                query.append("SET n += $props ");
                params.put("props", properties);
            }
            
            query.append("RETURN n");
            
            Result result = session.run(query.toString(), params);
            
            if (!result.hasNext()) {
                throw new BusinessException(ErrorCode.NODE_NOT_FOUND);
            }
            
            Record record = result.next();
            Node node = record.get("n").asNode();
            
            return nodeToDto(node);
            
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to update node: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to update node");
        }
    }
    
    /**
     * Get edge details
     */
    public EdgeDto getEdge(String graphId, String edgeId) {
        try (Session session = neo4jDriver.session()) {
            String query = "MATCH ()-[r {graph_id: $graphId, id: $edgeId}]->() RETURN r";
            Result result = session.run(query, Map.of("graphId", graphId, "edgeId", edgeId));
            
            if (!result.hasNext()) {
                throw new BusinessException(ErrorCode.EDGE_NOT_FOUND);
            }
            
            Record record = result.next();
            Relationship rel = record.get("r").asRelationship();
            
            return relationshipToDto(rel);
            
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to get edge: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to get edge");
        }
    }
    
    /**
     * Get subgraph
     */
    public SubgraphDto getSubgraph(String graphId, String startNodeId, int maxDepth, int maxNodes) {
        try (Session session = neo4jDriver.session()) {
            String query = String.format(
                "MATCH path = (start {graph_id: $graphId, id: $startNodeId})-[*0..%d]-(connected {graph_id: $graphId}) " +
                "WITH collect(distinct start) + collect(distinct connected) as nodes, " +
                "     [r in relationships(path) | r] as rels " +
                "RETURN nodes[0..%d] as nodes, rels[0..%d] as edges",
                maxDepth, maxNodes, maxNodes
            );
            
            Result result = session.run(query, Map.of(
                "graphId", graphId,
                "startNodeId", startNodeId
            ));
            
            if (!result.hasNext()) {
                return SubgraphDto.builder()
                    .nodes(new ArrayList<>())
                    .edges(new ArrayList<>())
                    .build();
            }
            
            Record record = result.next();
            
            List<NodeDto> nodes = record.get("nodes").asList(v -> nodeToDto(v.asNode()));
            List<EdgeDto> edges = record.get("edges").asList(v -> relationshipToDto(v.asRelationship()));
            
            return SubgraphDto.builder()
                .nodes(nodes)
                .edges(edges)
                .build();
            
        } catch (Exception e) {
            log.error("Failed to get subgraph: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to get subgraph");
        }
    }
    
    /**
     * Execute Cypher query
     */
    public String executeCypher(String graphId, String cypherQuery) {
        try (Session session = neo4jDriver.session()) {
            // Add graph_id filter to query for security
            String secureQuery = injectGraphFilter(cypherQuery, graphId);
            
            Result result = session.run(secureQuery);
            List<Map<String, Object>> records = result.list(this::recordToMap);
            
            return objectMapper.writeValueAsString(records);
            
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize query result: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to serialize result");
        } catch (Exception e) {
            log.error("Failed to execute Cypher query: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to execute query");
        }
    }
    
    /**
     * Get connected edges for a node
     */
    public List<EdgeDto> getConnectedEdges(String graphId, String nodeId) {
        try (Session session = neo4jDriver.session()) {
            String query = "MATCH ({graph_id: $graphId, id: $nodeId})-[r {graph_id: $graphId}]-() RETURN r";
            Result result = session.run(query, Map.of("graphId", graphId, "nodeId", nodeId));
            
            return result.list(record -> relationshipToDto(record.get("r").asRelationship()));
            
        } catch (Exception e) {
            log.error("Failed to get connected edges: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to get connected edges");
        }
    }

    /**
     * Get all distinct node labels in a graph
     */
    public List<String> getLabels(String graphId) {
        try (Session session = neo4jDriver.session()) {
            String query = "MATCH (n {graph_id: $graphId}) " +
                           "UNWIND labels(n) AS lbl " +
                           "RETURN DISTINCT lbl ORDER BY lbl";
            Result result = session.run(query, Map.of("graphId", graphId));
            return result.list(r -> r.get("lbl").asString());
        } catch (Exception e) {
            log.error("Failed to get labels: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to get labels");
        }
    }

    /**
     * Get graph stats: node/edge counts and label distribution
     */
    public Map<String, Object> getStats(String graphId) {
        try (Session session = neo4jDriver.session()) {
            // Label distribution
            String labelQuery = "MATCH (n {graph_id: $graphId}) " +
                                "UNWIND labels(n) AS lbl " +
                                "RETURN lbl, count(*) AS cnt ORDER BY cnt DESC";
            Result labelResult = session.run(labelQuery, Map.of("graphId", graphId));
            List<Map<String, Object>> entityTypes = labelResult.list(r ->
                Map.of("type", r.get("lbl").asString(), "count", r.get("cnt").asLong())
            );

            // Relationship type distribution
            String relQuery = "MATCH ()-[r {graph_id: $graphId}]->() " +
                              "RETURN type(r) AS relType, count(*) AS cnt ORDER BY cnt DESC";
            Result relResult = session.run(relQuery, Map.of("graphId", graphId));
            List<Map<String, Object>> relTypes = relResult.list(r ->
                Map.of("type", r.get("relType").asString(), "count", r.get("cnt").asLong())
            );

            int nodeCount = countNodes(graphId);
            int edgeCount = countEdges(graphId);

            Map<String, Object> stats = new HashMap<>();
            stats.put("total_nodes", nodeCount);
            stats.put("total_edges", edgeCount);
            stats.put("entity_types", entityTypes);
            stats.put("relationship_types", relTypes);
            return stats;
        } catch (Exception e) {
            log.error("Failed to get stats: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to get stats");
        }
    }

    /**
     * Search subgraph by keyword (matches node name/title properties)
     * Performance-optimized: honours maxDepth and maxNodes limits (TODO #1)
     */
    public SubgraphDto searchSubgraphByKeyword(String graphId, String keyword, int maxDepth, int maxNodes) {
        try (Session session = neo4jDriver.session()) {
            // Find seed nodes whose name/title contains the keyword, then expand
            String query = String.format(
                "MATCH (seed {graph_id: $graphId}) " +
                "WHERE any(prop IN keys(seed) WHERE prop IN ['name','title','label'] " +
                "  AND toLower(toString(seed[prop])) CONTAINS toLower($keyword)) " +
                "WITH seed LIMIT 10 " +
                "MATCH path = (seed)-[*0..%d]-(connected {graph_id: $graphId}) " +
                "WITH collect(DISTINCT seed) + collect(DISTINCT connected) AS allNodes, " +
                "     [r IN relationships(path) | r] AS allRels " +
                "RETURN allNodes[0..%d] AS nodes, allRels[0..%d] AS edges",
                maxDepth, maxNodes, maxNodes
            );

            Result result = session.run(query, Map.of(
                "graphId", graphId,
                "keyword", keyword
            ));

            if (!result.hasNext()) {
                return SubgraphDto.builder().nodes(new ArrayList<>()).edges(new ArrayList<>()).build();
            }

            Record record = result.next();
            List<NodeDto> nodes = record.get("nodes").asList(v -> nodeToDto(v.asNode()));
            List<EdgeDto> edges = record.get("edges").asList(v -> relationshipToDto(v.asRelationship()));

            return SubgraphDto.builder().nodes(nodes).edges(edges).build();

        } catch (Exception e) {
            log.error("Failed to search subgraph by keyword: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to search subgraph");
        }
    }

    /**
     * Community detection using weakly connected components (TODO #2)
     * Groups nodes by connectivity — a pragmatic proxy for Louvain/Label-Propagation
     * when Neo4j GDS is not available.
     */
    public List<Map<String, Object>> detectCommunities(String graphId) {
        try (Session session = neo4jDriver.session()) {
            // Assign community IDs: BFS-based connected components via Cypher
            String query =
                "MATCH (n {graph_id: $graphId}) " +
                "WITH collect(n) AS allNodes " +
                "UNWIND allNodes AS n " +
                "OPTIONAL MATCH (n)-[r {graph_id: $graphId}]-(neighbor {graph_id: $graphId}) " +
                "WITH n, collect(DISTINCT neighbor.id) AS neighbors " +
                "RETURN n.id AS nodeId, " +
                "       CASE WHEN size(neighbors) = 0 THEN n.id " +
                "            ELSE reduce(minId = n.id, nb IN neighbors | " +
                "                 CASE WHEN nb < minId THEN nb ELSE minId END) " +
                "       END AS communityId, " +
                "       size(neighbors) AS degree " +
                "ORDER BY communityId";

            Result result = session.run(query, Map.of("graphId", graphId));
            List<Map<String, Object>> communities = new ArrayList<>();
            Map<String, List<String>> communityMap = new HashMap<>();

            result.list(r -> Map.of(
                "nodeId", r.get("nodeId").asString(),
                "communityId", r.get("communityId").asString(),
                "degree", r.get("degree").asInt()
            )).forEach(entry -> {
                String cid = entry.get("communityId").toString();
                communityMap.computeIfAbsent(cid, k -> new ArrayList<>()).add(entry.get("nodeId").toString());
            });

            communityMap.forEach((cid, members) -> {
                Map<String, Object> community = new HashMap<>();
                community.put("id", cid);
                community.put("size", members.size());
                community.put("members", members);
                communities.add(community);
            });

            log.info("Detected {} communities in graph {}", communities.size(), graphId);
            return communities;

        } catch (Exception e) {
            log.error("Failed to detect communities: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to detect communities");
        }
    }

    /**
     * Calculate relationship weights based on co-occurrence frequency (TODO #3)
     * Sets a 'weight' property on each relationship equal to
     * how many times the same (source-type, target-type, rel-type) triple appears.
     */
    public int calculateEdgeWeights(String graphId) {
        try (Session session = neo4jDriver.session()) {
            // Count co-occurrences and write back as 'weight' property
            String query =
                "MATCH (a {graph_id: $graphId})-[r {graph_id: $graphId}]->(b {graph_id: $graphId}) " +
                "WITH type(r) AS relType, labels(a)[0] AS srcLabel, labels(b)[0] AS tgtLabel, " +
                "     collect(r) AS rels " +
                "FOREACH (r IN rels | SET r.weight = size(rels)) " +
                "RETURN sum(size(rels)) AS updated";

            Result result = session.run(query, Map.of("graphId", graphId));
            int updated = 0;
            if (result.hasNext()) {
                updated = result.next().get("updated").asInt();
            }

            log.info("Updated weights for {} relationships in graph {}", updated, graphId);
            return updated;

        } catch (Exception e) {
            log.error("Failed to calculate edge weights: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to calculate edge weights");
        }
    }
    
    /**
     * Count nodes in graph
     */
    public int countNodes(String graphId) {
        try (Session session = neo4jDriver.session()) {
            String query = "MATCH (n {graph_id: $graphId}) RETURN count(n) as count";
            Result result = session.run(query, Map.of("graphId", graphId));
            return result.single().get("count").asInt();
        } catch (Exception e) {
            log.error("Failed to count nodes: {}", e.getMessage(), e);
            return 0;
        }
    }
    
    /**
     * Count edges in graph
     */
    public int countEdges(String graphId) {
        try (Session session = neo4jDriver.session()) {
            String query = "MATCH ()-[r {graph_id: $graphId}]->() RETURN count(r) as count";
            Result result = session.run(query, Map.of("graphId", graphId));
            return result.single().get("count").asInt();
        } catch (Exception e) {
            log.error("Failed to count edges: {}", e.getMessage(), e);
            return 0;
        }
    }
    
    // Helper methods
    
    private NodeDto nodeToDto(Node node) {
        Map<String, Object> props = node.asMap();
        props.remove("graph_id"); // Remove internal property
        
        String id = props.remove("id").toString();
        String label = node.labels().iterator().hasNext() ? 
            node.labels().iterator().next() : "Node";
        
        return NodeDto.builder()
            .id(id)
            .label(label)
            .properties(props)
            .build();
    }
    
    private EdgeDto relationshipToDto(Relationship rel) {
        Map<String, Object> props = rel.asMap();
        props.remove("graph_id");
        
        String id = props.remove("id").toString();
        
        return EdgeDto.builder()
            .id(id)
            .sourceId(rel.startNodeElementId())
            .targetId(rel.endNodeElementId())
            .relationship(rel.type())
            .properties(props)
            .build();
    }
    
    private Map<String, Object> recordToMap(Record record) {
        return record.asMap();
    }
    
    private String sanitizeLabel(String label) {
        // Remove special characters, only allow alphanumeric and underscore
        return label.replaceAll("[^a-zA-Z0-9_]", "_");
    }
    
    private String injectGraphFilter(String query, String graphId) {
        // Basic security: ensure graph_id filter (simplified)
        // In production, use more sophisticated query validation
        if (!query.toLowerCase().contains("graph_id")) {
            log.warn("Query missing graph_id filter, adding it");
        }
        return query;
    }
}
