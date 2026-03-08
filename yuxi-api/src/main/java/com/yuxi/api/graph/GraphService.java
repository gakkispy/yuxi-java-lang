package com.yuxi.api.graph;

import com.yuxi.api.graph.dto.CreateGraphRequest;
import com.yuxi.api.graph.dto.CreateGraphResponse;
import com.yuxi.api.graph.dto.DeleteGraphRequest;
import com.yuxi.api.graph.dto.DeleteGraphResponse;
import com.yuxi.api.graph.dto.GetGraphRequest;
import com.yuxi.api.graph.dto.GetGraphResponse;
import com.yuxi.api.graph.dto.GetNodeRequest;
import com.yuxi.api.graph.dto.GetNodeResponse;
import com.yuxi.api.graph.dto.GetSubgraphRequest;
import com.yuxi.api.graph.dto.GetSubgraphResponse;
import com.yuxi.api.graph.dto.ListGraphsRequest;
import com.yuxi.api.graph.dto.ListGraphsResponse;
import com.yuxi.api.graph.dto.QueryGraphRequest;
import com.yuxi.api.graph.dto.QueryGraphResponse;
import com.yuxi.api.graph.dto.SemanticQueryRequest;
import com.yuxi.api.graph.dto.SemanticQueryResponse;
import com.yuxi.api.graph.dto.UpdateGraphRequest;
import com.yuxi.api.graph.dto.UpdateGraphResponse;

/**
 * Graph Service Interface
 */
public interface GraphService {
    
    /**
     * Create a new knowledge graph
     */
    CreateGraphResponse createGraph(CreateGraphRequest request);
    
    /**
     * List knowledge graphs with pagination
     */
    ListGraphsResponse listGraphs(ListGraphsRequest request);
    
    /**
     * Get graph details
     */
    GetGraphResponse getGraph(GetGraphRequest request);
    
    /**
     * Update graph metadata
     */
    UpdateGraphResponse updateGraph(UpdateGraphRequest request);
    
    /**
     * Delete a knowledge graph
     */
    DeleteGraphResponse deleteGraph(DeleteGraphRequest request);
    
    /**
     * Get subgraph starting from a node
     */
    GetSubgraphResponse getSubgraph(GetSubgraphRequest request);
    
    /**
     * Execute Cypher query on graph
     */
    QueryGraphResponse queryGraph(QueryGraphRequest request);

    /**
     * Execute semantic graph query (keyword/threshold/hops)
     */
    SemanticQueryResponse semanticQuery(SemanticQueryRequest request);
    
    /**
     * Get node details with connected edges
     */
    GetNodeResponse getNode(GetNodeRequest request);
}
