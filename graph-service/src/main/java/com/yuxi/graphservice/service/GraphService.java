package com.yuxi.graphservice.service;

import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.common.util.IdGenerator;
import com.yuxi.graphservice.dto.CreateGraphRequest;
import com.yuxi.graphservice.dto.EdgeDto;
import com.yuxi.graphservice.dto.GraphDto;
import com.yuxi.graphservice.dto.NodeDto;
import com.yuxi.graphservice.dto.SubgraphDto;
import com.yuxi.graphservice.entity.GraphMetadata;
import com.yuxi.graphservice.repository.GraphMetadataRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Graph Service
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class GraphService {
    
    private final GraphMetadataRepository graphMetadataRepository;
    private final Neo4jService neo4jService;
    private final ObjectMapper objectMapper;
    
    /**
     * Create graph
     */
    @Transactional
    public GraphDto createGraph(CreateGraphRequest request) {
        String graphId = IdGenerator.uuid();
        
        // Create metadata
        GraphMetadata metadata = new GraphMetadata();
        metadata.setGraphId(graphId);
        metadata.setName(request.getName());
        metadata.setDescription(request.getDescription());
        metadata.setKbId(request.getKbId());
        metadata.setUserId(request.getUserId());
        metadata.setNodeCount(0);
        metadata.setEdgeCount(0);
        
        metadata = graphMetadataRepository.save(metadata);
        
        // Create graph namespace in Neo4j
        neo4jService.createGraphNamespace(graphId);
        
        log.info("Graph created: {}", graphId);
        
        return toDto(metadata);
    }
    
    /**
     * Get graph
     */
    public GraphDto getGraph(String graphId) {
        GraphMetadata metadata = graphMetadataRepository.findById(graphId)
            .orElseThrow(() -> new BusinessException(ErrorCode.GRAPH_NOT_FOUND));
        
        // Sync counts with Neo4j
        int nodeCount = neo4jService.countNodes(graphId);
        int edgeCount = neo4jService.countEdges(graphId);
        
        metadata.setNodeCount(nodeCount);
        metadata.setEdgeCount(edgeCount);
        graphMetadataRepository.save(metadata);
        
        return toDto(metadata);
    }
    
    /**
     * List graphs
     */
    public PageResponse<GraphDto> listGraphs(Integer userId, String kbId, PageRequest pageRequest) {
        Pageable pageable = pageRequest.toPageable();
        
        Page<GraphMetadata> page;
        if (kbId != null) {
            page = graphMetadataRepository.findByUserIdAndKbIdOrderByUpdatedAtDesc(userId, kbId, pageable);
        } else {
            page = graphMetadataRepository.findByUserIdOrderByUpdatedAtDesc(userId, pageable);
        }
        
        return PageResponse.<GraphDto>builder()
            .items(page.getContent().stream().map(this::toDto).toList())
            .total(page.getTotalElements())
            .page(page.getNumber() + 1)
            .pageSize(page.getSize())
            .totalPages(page.getTotalPages())
            .build();
    }
    
    /**
     * Update graph
     */
    @Transactional
    public GraphDto updateGraph(String graphId, String name, String description) {
        GraphMetadata metadata = graphMetadataRepository.findById(graphId)
            .orElseThrow(() -> new BusinessException(ErrorCode.GRAPH_NOT_FOUND));
        
        if (name != null) {
            metadata.setName(name);
        }
        if (description != null) {
            metadata.setDescription(description);
        }
        
        metadata = graphMetadataRepository.save(metadata);
        
        log.info("Graph updated: {}", graphId);
        
        return toDto(metadata);
    }
    
    /**
     * Delete graph
     */
    @Transactional
    public void deleteGraph(String graphId) {
        GraphMetadata metadata = graphMetadataRepository.findById(graphId)
            .orElseThrow(() -> new BusinessException(ErrorCode.GRAPH_NOT_FOUND));
        
        // Delete from Neo4j
        neo4jService.deleteGraph(graphId);
        
        // Delete metadata
        graphMetadataRepository.delete(metadata);
        
        log.info("Graph deleted: {}", graphId);
    }
    
    /**
     * Add nodes
     */
    @Transactional
    public List<String> addNodes(String graphId, List<NodeDto> nodes) {
        // Validate graph exists
        if (!graphMetadataRepository.existsById(graphId)) {
            throw new BusinessException(ErrorCode.GRAPH_NOT_FOUND);
        }
        
        List<String> nodeIds = neo4jService.addNodes(graphId, nodes);
        
        // Update node count
        graphMetadataRepository.updateNodeCount(graphId, nodes.size());
        
        log.info("Added {} nodes to graph {}", nodes.size(), graphId);
        
        return nodeIds;
    }
    
    /**
     * Add edges
     */
    @Transactional
    public List<String> addEdges(String graphId, List<EdgeDto> edges) {
        // Validate graph exists
        if (!graphMetadataRepository.existsById(graphId)) {
            throw new BusinessException(ErrorCode.GRAPH_NOT_FOUND);
        }
        
        List<String> edgeIds = neo4jService.addEdges(graphId, edges);
        
        // Update edge count
        graphMetadataRepository.updateEdgeCount(graphId, edges.size());
        
        log.info("Added {} edges to graph {}", edges.size(), graphId);
        
        return edgeIds;
    }
    
    /**
     * Get node
     */
    public NodeDto getNode(String graphId, String nodeId) {
        // Validate graph exists
        if (!graphMetadataRepository.existsById(graphId)) {
            throw new BusinessException(ErrorCode.GRAPH_NOT_FOUND);
        }
        
        return neo4jService.getNode(graphId, nodeId);
    }
    
    /**
     * Update node
     */
    public NodeDto updateNode(String graphId, String nodeId, String label, Map<String, Object> properties) {
        // Validate graph exists
        if (!graphMetadataRepository.existsById(graphId)) {
            throw new BusinessException(ErrorCode.GRAPH_NOT_FOUND);
        }
        
        return neo4jService.updateNode(graphId, nodeId, label, properties);
    }
    
    /**
     * Get edge
     */
    public EdgeDto getEdge(String graphId, String edgeId) {
        // Validate graph exists
        if (!graphMetadataRepository.existsById(graphId)) {
            throw new BusinessException(ErrorCode.GRAPH_NOT_FOUND);
        }
        
        return neo4jService.getEdge(graphId, edgeId);
    }
    
    /**
     * Get subgraph
     */
    public SubgraphDto getSubgraph(String graphId, String startNodeId, int maxDepth, int maxNodes) {
        // Validate graph exists
        if (!graphMetadataRepository.existsById(graphId)) {
            throw new BusinessException(ErrorCode.GRAPH_NOT_FOUND);
        }
        
        return neo4jService.getSubgraph(graphId, startNodeId, maxDepth, maxNodes);
    }
    
    /**
     * Execute Cypher query
     */
    public String executeCypher(String graphId, String cypherQuery) {
        // Validate graph exists
        if (!graphMetadataRepository.existsById(graphId)) {
            throw new BusinessException(ErrorCode.GRAPH_NOT_FOUND);
        }
        
        return neo4jService.executeCypher(graphId, cypherQuery);
    }

    /**
     * Semantic query facade for keyword/threshold/hops style calls.
     */
    public String semanticQuery(String graphId, String keyword, Double threshold, Integer hops, Integer maxNodes) {
        if (!graphMetadataRepository.existsById(graphId)) {
            throw new BusinessException(ErrorCode.GRAPH_NOT_FOUND);
        }

        String normalizedKeyword = keyword == null ? "" : keyword.trim();
        if (normalizedKeyword.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "keyword is required");
        }

        int safeHops = hops == null ? 2 : Math.max(1, Math.min(4, hops));
        int safeMaxNodes = maxNodes == null ? 100 : Math.max(1, Math.min(500, maxNodes));

        SubgraphDto subgraph = neo4jService.searchSubgraphByKeyword(graphId, normalizedKeyword, safeHops, safeMaxNodes);

        try {
            return objectMapper.writeValueAsString(Map.of(
                "mode", "semantic",
                "graph_id", graphId,
                "keyword", normalizedKeyword,
                "threshold", threshold == null ? 0.9 : threshold,
                "hops", safeHops,
                "max_nodes", safeMaxNodes,
                "nodes", subgraph.getNodes(),
                "edges", subgraph.getEdges(),
                "node_count", subgraph.getNodes() == null ? 0 : subgraph.getNodes().size(),
                "edge_count", subgraph.getEdges() == null ? 0 : subgraph.getEdges().size()
            ));
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to serialize semantic query result");
        }
    }
    
    /**
     * Get connected edges
     */
    public List<EdgeDto> getConnectedEdges(String graphId, String nodeId) {
        return neo4jService.getConnectedEdges(graphId, nodeId);
    }

    /**
     * Get all node labels in a graph
     */
    public List<String> getGraphLabels(String graphId) {
        if (!graphMetadataRepository.existsById(graphId)) {
            throw new BusinessException(ErrorCode.GRAPH_NOT_FOUND);
        }
        return neo4jService.getLabels(graphId);
    }

    /**
     * Get graph statistics (node/edge counts + label distribution)
     */
    public Map<String, Object> getGraphStats(String graphId) {
        if (!graphMetadataRepository.existsById(graphId)) {
            throw new BusinessException(ErrorCode.GRAPH_NOT_FOUND);
        }
        return neo4jService.getStats(graphId);
    }

    /**
     * Search subgraph by keyword (node name/title property match)
     */
    public SubgraphDto searchSubgraphByKeyword(String graphId, String keyword, int maxDepth, int maxNodes) {
        if (!graphMetadataRepository.existsById(graphId)) {
            throw new BusinessException(ErrorCode.GRAPH_NOT_FOUND);
        }
        return neo4jService.searchSubgraphByKeyword(graphId, keyword, maxDepth, maxNodes);
    }

    /**
     * Detect communities (weakly connected components)
     */
    public List<Map<String, Object>> detectCommunities(String graphId) {
        if (!graphMetadataRepository.existsById(graphId)) {
            throw new BusinessException(ErrorCode.GRAPH_NOT_FOUND);
        }
        return neo4jService.detectCommunities(graphId);
    }

    /**
     * Calculate relationship weights based on co-occurrence
     */
    public int calculateEdgeWeights(String graphId) {
        if (!graphMetadataRepository.existsById(graphId)) {
            throw new BusinessException(ErrorCode.GRAPH_NOT_FOUND);
        }
        return neo4jService.calculateEdgeWeights(graphId);
    }
    
    /**
     * Convert to DTO
     */
    private GraphDto toDto(GraphMetadata metadata) {
        return GraphDto.builder()
            .graphId(metadata.getGraphId())
            .name(metadata.getName())
            .description(metadata.getDescription())
            .kbId(metadata.getKbId())
            .nodeCount(metadata.getNodeCount())
            .edgeCount(metadata.getEdgeCount())
            .createdAt(metadata.getCreatedAt())
            .updatedAt(metadata.getUpdatedAt())
            .build();
    }
}
