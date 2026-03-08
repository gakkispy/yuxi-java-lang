package com.yuxi.graphservice.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.dto.Result;
import com.yuxi.graphservice.dto.CreateGraphRequest;
import com.yuxi.graphservice.dto.EdgeDto;
import com.yuxi.graphservice.dto.GraphDto;
import com.yuxi.graphservice.dto.NodeDto;
import com.yuxi.graphservice.dto.SubgraphDto;
import com.yuxi.graphservice.service.GraphService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Graph REST Controller
 */
@Tag(name = "Graph", description = "Knowledge Graph Management")
@RestController
@RequestMapping("/api/graph")
@RequiredArgsConstructor
public class GraphController {
    
    private final GraphService graphService;
    
    @Operation(summary = "Create Graph")
    @PostMapping
    public Result<GraphDto> createGraph(@Valid @RequestBody CreateGraphRequest request) {
        return Result.success(graphService.createGraph(request));
    }
    
    @Operation(summary = "Get Graph")
    @GetMapping("/{graphId}")
    public Result<GraphDto> getGraph(@PathVariable String graphId) {
        return Result.success(graphService.getGraph(graphId));
    }
    
    @Operation(summary = "List Graphs")
    @GetMapping
    public Result<PageResponse<GraphDto>> listGraphs(
        @RequestAttribute("userId") Integer userId,
        @RequestParam(required = false) String kbId,
        @Valid PageRequest pageRequest
    ) {
        return Result.success(graphService.listGraphs(userId, kbId, pageRequest));
    }
    
    @Operation(summary = "Update Graph")
    @PutMapping("/{graphId}")
    public Result<GraphDto> updateGraph(
        @PathVariable String graphId,
        @RequestParam(required = false) String name,
        @RequestParam(required = false) String description
    ) {
        return Result.success(graphService.updateGraph(graphId, name, description));
    }
    
    @Operation(summary = "Delete Graph")
    @DeleteMapping("/{graphId}")
    public Result<Void> deleteGraph(@PathVariable String graphId) {
        graphService.deleteGraph(graphId);
        return Result.success();
    }
    
    @Operation(summary = "Add Nodes")
    @PostMapping("/{graphId}/nodes")
    public Result<List<String>> addNodes(
        @PathVariable String graphId,
        @RequestBody List<NodeDto> nodes
    ) {
        return Result.success(graphService.addNodes(graphId, nodes));
    }
    
    @Operation(summary = "Get Node")
    @GetMapping("/{graphId}/nodes/{nodeId}")
    public Result<NodeDto> getNode(
        @PathVariable String graphId,
        @PathVariable String nodeId
    ) {
        NodeDto node = graphService.getNode(graphId, nodeId);
        return Result.success(node);
    }
    
    @Operation(summary = "Update Node")
    @PutMapping("/{graphId}/nodes/{nodeId}")
    public Result<NodeDto> updateNode(
        @PathVariable String graphId,
        @PathVariable String nodeId,
        @RequestParam(required = false) String label,
        @RequestBody(required = false) Map<String, Object> properties
    ) {
        return Result.success(graphService.updateNode(graphId, nodeId, label, properties));
    }
    
    @Operation(summary = "Add Edges")
    @PostMapping("/{graphId}/edges")
    public Result<List<String>> addEdges(
        @PathVariable String graphId,
        @RequestBody List<EdgeDto> edges
    ) {
        return Result.success(graphService.addEdges(graphId, edges));
    }
    
    @Operation(summary = "Get Edge")
    @GetMapping("/{graphId}/edges/{edgeId}")
    public Result<EdgeDto> getEdge(
        @PathVariable String graphId,
        @PathVariable String edgeId
    ) {
        return Result.success(graphService.getEdge(graphId, edgeId));
    }
    
    @Operation(summary = "Get Subgraph")
    @GetMapping("/{graphId}/subgraph")
    public Result<SubgraphDto> getSubgraph(
        @PathVariable String graphId,
        @RequestParam String startNodeId,
        @RequestParam(defaultValue = "2") int maxDepth,
        @RequestParam(defaultValue = "100") int maxNodes
    ) {
        return Result.success(graphService.getSubgraph(graphId, startNodeId, maxDepth, maxNodes));
    }
    
    @Operation(summary = "Execute Cypher Query")
    @PostMapping("/{graphId}/query")
    public Result<String> executeCypher(
        @PathVariable String graphId,
        @RequestBody Map<String, String> request
    ) {
        String cypher = request.get("query");
        return Result.success(graphService.executeCypher(graphId, cypher));
    }

    @Operation(summary = "Semantic Graph Query")
    @PostMapping("/{graphId}/query/semantic")
    public Result<String> semanticQuery(
        @PathVariable String graphId,
        @RequestBody Map<String, Object> request
    ) {
        String keyword = request.get("keyword") == null ? "" : request.get("keyword").toString();
        Double threshold = request.get("threshold") instanceof Number n ? n.doubleValue() : null;
        Integer hops = request.get("hops") instanceof Number n ? n.intValue() : null;
        Integer maxNodes = request.get("max_nodes") instanceof Number n ? n.intValue() : null;
        return Result.success(graphService.semanticQuery(graphId, keyword, threshold, hops, maxNodes));
    }

    @Operation(summary = "Get Graph Labels")
    @GetMapping("/{graphId}/labels")
    public Result<List<String>> getLabels(@PathVariable String graphId) {
        return Result.success(graphService.getGraphLabels(graphId));
    }

    @Operation(summary = "Get Graph Stats")
    @GetMapping("/{graphId}/stats")
    public Result<Map<String, Object>> getStats(@PathVariable String graphId) {
        return Result.success(graphService.getGraphStats(graphId));
    }

    @Operation(summary = "Search Subgraph by Keyword")
    @GetMapping("/{graphId}/subgraph/search")
    public Result<SubgraphDto> searchSubgraph(
        @PathVariable String graphId,
        @RequestParam String keyword,
        @RequestParam(defaultValue = "2") int maxDepth,
        @RequestParam(defaultValue = "100") int maxNodes
    ) {
        return Result.success(graphService.searchSubgraphByKeyword(graphId, keyword, maxDepth, maxNodes));
    }

    @Operation(summary = "Detect Communities")
    @PostMapping("/{graphId}/communities")
    public Result<List<Map<String, Object>>> detectCommunities(@PathVariable String graphId) {
        return Result.success(graphService.detectCommunities(graphId));
    }

    @Operation(summary = "Calculate Edge Weights")
    @PostMapping("/{graphId}/weights")
    public Result<Integer> calculateEdgeWeights(@PathVariable String graphId) {
        return Result.success(graphService.calculateEdgeWeights(graphId));
    }
}
