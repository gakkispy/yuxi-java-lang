package com.yuxi.graphservice.dubbo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import org.apache.dubbo.config.annotation.DubboService;

import com.yuxi.api.common.PaginationMeta;
import com.yuxi.api.common.PaginationRequest;
import com.yuxi.api.common.Status;
import com.yuxi.api.graph.GraphService;
import com.yuxi.api.graph.dto.CreateGraphRequest;
import com.yuxi.api.graph.dto.CreateGraphResponse;
import com.yuxi.api.graph.dto.DeleteGraphRequest;
import com.yuxi.api.graph.dto.DeleteGraphResponse;
import com.yuxi.api.graph.dto.EdgeInfo;
import com.yuxi.api.graph.dto.GetGraphRequest;
import com.yuxi.api.graph.dto.GetGraphResponse;
import com.yuxi.api.graph.dto.GetNodeRequest;
import com.yuxi.api.graph.dto.GetNodeResponse;
import com.yuxi.api.graph.dto.GetSubgraphRequest;
import com.yuxi.api.graph.dto.GetSubgraphResponse;
import com.yuxi.api.graph.dto.GraphInfo;
import com.yuxi.api.graph.dto.ListGraphsRequest;
import com.yuxi.api.graph.dto.ListGraphsResponse;
import com.yuxi.api.graph.dto.NodeInfo;
import com.yuxi.api.graph.dto.QueryGraphRequest;
import com.yuxi.api.graph.dto.QueryGraphResponse;
import com.yuxi.api.graph.dto.SemanticQueryRequest;
import com.yuxi.api.graph.dto.SemanticQueryResponse;
import com.yuxi.api.graph.dto.UpdateGraphRequest;
import com.yuxi.api.graph.dto.UpdateGraphResponse;
import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.graphservice.dto.EdgeDto;
import com.yuxi.graphservice.dto.GraphDto;
import com.yuxi.graphservice.dto.NodeDto;
import com.yuxi.graphservice.dto.SubgraphDto;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Graph Dubbo Service Implementation
 */
@Slf4j
@DubboService(version = "1.0.0", group = "yuxi-know")
@RequiredArgsConstructor
public class GraphDubboServiceImpl implements GraphService {
    
    private final com.yuxi.graphservice.service.GraphService internalGraphService;
    
    @Override
    public CreateGraphResponse createGraph(CreateGraphRequest request) {
        try {
            log.info("Creating graph: name={}, kbId={}, userId={}", 
                request.getName(), request.getKbId(), request.getUserId());
            
            com.yuxi.graphservice.dto.CreateGraphRequest internalRequest = new com.yuxi.graphservice.dto.CreateGraphRequest();
            internalRequest.setName(request.getName());
            internalRequest.setDescription(request.getDescription());
            internalRequest.setKbId(request.getKbId());
            internalRequest.setUserId(request.getUserId());
            
            GraphDto graph = internalGraphService.createGraph(internalRequest);
            
            CreateGraphResponse response = new CreateGraphResponse();
            response.setStatus(Status.success());
            response.setGraphId(graph.getGraphId());
            response.setName(graph.getName());
            response.setDescription(graph.getDescription());
            response.setKbId(graph.getKbId());
            response.setNodeCount(graph.getNodeCount());
            response.setEdgeCount(graph.getEdgeCount());
            response.setCreatedAt(graph.getCreatedAt() != null ? graph.getCreatedAt().toString() : null);
            
            log.info("Graph created successfully: graphId={}", graph.getGraphId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error creating graph: {}", e.getMessage());
            CreateGraphResponse response = new CreateGraphResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error creating graph", e);
            CreateGraphResponse response = new CreateGraphResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to create graph: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public ListGraphsResponse listGraphs(ListGraphsRequest request) {
        try {
            log.info("Listing graphs: userId={}, kbId={}", request.getUserId(), request.getKbId());
            
            PaginationRequest pagination = request.getPagination();
            int page = pagination != null && pagination.getPage() != null ? pagination.getPage() - 1 : 0;
            int pageSize = pagination != null && pagination.getPageSize() != null ? pagination.getPageSize() : 20;
            
            PageRequest pageRequest = PageRequest.builder()
                .page(page)
                .pageSize(pageSize)
                .build();
            
            PageResponse<GraphDto> pageResponse = internalGraphService.listGraphs(
                request.getUserId(),
                request.getKbId(),
                pageRequest
            );
            
            List<GraphInfo> graphInfos = pageResponse.getItems().stream()
                .map(graph -> {
                    GraphInfo info = new GraphInfo();
                    info.setGraphId(graph.getGraphId());
                    info.setName(graph.getName());
                    info.setDescription(graph.getDescription());
                    info.setKbId(graph.getKbId());
                    info.setNodeCount(graph.getNodeCount());
                    info.setEdgeCount(graph.getEdgeCount());
                    info.setCreatedAt(graph.getCreatedAt() != null ? graph.getCreatedAt().toString() : null);
                    info.setUpdatedAt(graph.getUpdatedAt() != null ? graph.getUpdatedAt().toString() : null);
                    return info;
                })
                .toList();
            
            PaginationMeta paginationMeta = new PaginationMeta();
            paginationMeta.setPage(pageResponse.getPage());
            paginationMeta.setPageSize(pageResponse.getPageSize());
            paginationMeta.setTotal((long) pageResponse.getTotal());
            paginationMeta.setTotalPages(pageResponse.getTotalPages());
            
            ListGraphsResponse response = new ListGraphsResponse();
            response.setStatus(Status.success());
            response.setGraphs(graphInfos);
            response.setPagination(paginationMeta);
            
            log.info("Retrieved {} graphs", graphInfos.size());
            return response;
            
        } catch (Exception e) {
            log.error("Error listing graphs", e);
            ListGraphsResponse response = new ListGraphsResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to list graphs: " + e.getMessage()));
            response.setGraphs(new ArrayList<>());
            return response;
        }
    }
    
    @Override
    public GetGraphResponse getGraph(GetGraphRequest request) {
        try {
            log.info("Getting graph: graphId={}", request.getGraphId());
            
            GraphDto graph = internalGraphService.getGraph(request.getGraphId());
            
            GetGraphResponse response = new GetGraphResponse();
            response.setStatus(Status.success());
            response.setGraphId(graph.getGraphId());
            response.setName(graph.getName());
            response.setDescription(graph.getDescription());
            response.setKbId(graph.getKbId());
            response.setNodeCount(graph.getNodeCount());
            response.setEdgeCount(graph.getEdgeCount());
            response.setCreatedAt(graph.getCreatedAt() != null ? graph.getCreatedAt().toString() : null);
            response.setUpdatedAt(graph.getUpdatedAt() != null ? graph.getUpdatedAt().toString() : null);
            
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error getting graph: {}", e.getMessage());
            GetGraphResponse response = new GetGraphResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error getting graph", e);
            GetGraphResponse response = new GetGraphResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to get graph: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public UpdateGraphResponse updateGraph(UpdateGraphRequest request) {
        try {
            log.info("Updating graph: graphId={}", request.getGraphId());
            
            GraphDto graph = internalGraphService.updateGraph(
                request.getGraphId(),
                request.getName(),
                request.getDescription()
            );
            
            UpdateGraphResponse response = new UpdateGraphResponse();
            response.setStatus(Status.success());
            response.setGraphId(graph.getGraphId());
            response.setName(graph.getName());
            response.setDescription(graph.getDescription());
            response.setUpdatedAt(graph.getUpdatedAt() != null ? graph.getUpdatedAt().toString() : null);
            
            log.info("Graph updated successfully: graphId={}", request.getGraphId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error updating graph: {}", e.getMessage());
            UpdateGraphResponse response = new UpdateGraphResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error updating graph", e);
            UpdateGraphResponse response = new UpdateGraphResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to update graph: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public DeleteGraphResponse deleteGraph(DeleteGraphRequest request) {
        try {
            log.info("Deleting graph: graphId={}", request.getGraphId());
            
            internalGraphService.deleteGraph(request.getGraphId());
            
            DeleteGraphResponse response = new DeleteGraphResponse();
            response.setStatus(Status.success());
            
            log.info("Graph deleted successfully: graphId={}", request.getGraphId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error deleting graph: {}", e.getMessage());
            DeleteGraphResponse response = new DeleteGraphResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error deleting graph", e);
            DeleteGraphResponse response = new DeleteGraphResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to delete graph: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public GetSubgraphResponse getSubgraph(GetSubgraphRequest request) {
        try {
            log.info("Getting subgraph: graphId={}, startNodeId={}, maxDepth={}", 
                request.getGraphId(), request.getStartNodeId(), request.getMaxDepth());
            
            SubgraphDto subgraph = internalGraphService.getSubgraph(
                request.getGraphId(),
                request.getStartNodeId(),
                request.getMaxDepth() != null ? request.getMaxDepth() : 2,
                request.getMaxNodes() != null ? request.getMaxNodes() : 100
            );
            
            List<NodeInfo> nodes = subgraph.getNodes().stream()
                .map(node -> {
                    NodeInfo info = new NodeInfo();
                    info.setNodeId(node.getId());
                    info.setLabel(node.getLabel());
                    info.setProperties(node.getProperties() != null ? new HashMap<>(node.getProperties()) : new HashMap<>());
                    return info;
                })
                .toList();
            
            List<EdgeInfo> edges = subgraph.getEdges().stream()
                .map(edge -> {
                    EdgeInfo info = new EdgeInfo();
                    info.setEdgeId(edge.getId());
                    info.setSourceNodeId(edge.getSourceId());
                    info.setTargetNodeId(edge.getTargetId());
                    info.setRelationshipType(edge.getRelationship());
                    info.setProperties(edge.getProperties() != null ? new HashMap<>(edge.getProperties()) : new HashMap<>());
                    return info;
                })
                .toList();
            
            GetSubgraphResponse response = new GetSubgraphResponse();
            response.setStatus(Status.success());
            response.setNodes(nodes);
            response.setEdges(edges);
            
            log.info("Retrieved subgraph with {} nodes and {} edges", nodes.size(), edges.size());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error getting subgraph: {}", e.getMessage());
            GetSubgraphResponse response = new GetSubgraphResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            response.setNodes(new ArrayList<>());
            response.setEdges(new ArrayList<>());
            return response;
        } catch (Exception e) {
            log.error("Error getting subgraph", e);
            GetSubgraphResponse response = new GetSubgraphResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to get subgraph: " + e.getMessage()));
            response.setNodes(new ArrayList<>());
            response.setEdges(new ArrayList<>());
            return response;
        }
    }
    
    @Override
    public QueryGraphResponse queryGraph(QueryGraphRequest request) {
        try {
            log.info("Querying graph: graphId={}", request.getGraphId());
            
            String result = internalGraphService.executeCypher(request.getGraphId(), request.getCypherQuery());
            
            QueryGraphResponse response = new QueryGraphResponse();
            response.setStatus(Status.success());
            response.setResult(result);
            
            log.info("Query executed successfully");
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error querying graph: {}", e.getMessage());
            QueryGraphResponse response = new QueryGraphResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error querying graph", e);
            QueryGraphResponse response = new QueryGraphResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to query graph: " + e.getMessage()));
            return response;
        }
    }

    @Override
    public SemanticQueryResponse semanticQuery(SemanticQueryRequest request) {
        try {
            log.info("Semantic querying graph: graphId={}, keyword={}", request.getGraphId(), request.getKeyword());

            String result = internalGraphService.semanticQuery(
                request.getGraphId(),
                request.getKeyword(),
                request.getThreshold(),
                request.getHops(),
                request.getMaxNodes()
            );

            SemanticQueryResponse response = new SemanticQueryResponse();
            response.setStatus(Status.success());
            response.setResult(result);
            return response;
        } catch (BusinessException e) {
            log.error("Business error semantic querying graph: {}", e.getMessage());
            SemanticQueryResponse response = new SemanticQueryResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error semantic querying graph", e);
            SemanticQueryResponse response = new SemanticQueryResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to semantic query graph: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public GetNodeResponse getNode(GetNodeRequest request) {
        try {
            log.info("Getting node: graphId={}, nodeId={}", request.getGraphId(), request.getNodeId());
            
            NodeDto node = internalGraphService.getNode(request.getGraphId(), request.getNodeId());
            List<EdgeDto> connectedEdges = internalGraphService.getConnectedEdges(request.getGraphId(), request.getNodeId());
            
            NodeInfo nodeInfo = new NodeInfo();
            nodeInfo.setNodeId(node.getId());
            nodeInfo.setLabel(node.getLabel());
            nodeInfo.setProperties(node.getProperties() != null ? new HashMap<>(node.getProperties()) : new HashMap<>());
            
            List<EdgeInfo> edgeInfos = connectedEdges.stream()
                .map(edge -> {
                    EdgeInfo info = new EdgeInfo();
                    info.setEdgeId(edge.getId());
                    info.setSourceNodeId(edge.getSourceId());
                    info.setTargetNodeId(edge.getTargetId());
                    info.setRelationshipType(edge.getRelationship());
                    info.setProperties(edge.getProperties() != null ? new HashMap<>(edge.getProperties()) : new HashMap<>());
                    return info;
                })
                .toList();
            
            GetNodeResponse response = new GetNodeResponse();
            response.setStatus(Status.success());
            response.setNode(nodeInfo);
            response.setConnectedEdges(edgeInfos);
            
            log.info("Retrieved node with {} connected edges", edgeInfos.size());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error getting node: {}", e.getMessage());
            GetNodeResponse response = new GetNodeResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error getting node", e);
            GetNodeResponse response = new GetNodeResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to get node: " + e.getMessage()));
            return response;
        }
    }
}
