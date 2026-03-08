package com.yuxi.api.agent;

import java.util.concurrent.CompletableFuture;

import com.yuxi.api.agent.dto.CheckProviderRequest;
import com.yuxi.api.agent.dto.CheckProviderResponse;
import com.yuxi.api.agent.dto.CompleteRequest;
import com.yuxi.api.agent.dto.CompleteResponse;
import com.yuxi.api.agent.dto.CompleteWithRAGRequest;
import com.yuxi.api.agent.dto.ExecuteAgentRequest;
import com.yuxi.api.agent.dto.ExecuteAgentResponse;
import com.yuxi.api.agent.dto.ExecuteAgentSyncRequest;
import com.yuxi.api.agent.dto.ExecuteAgentSyncResponse;
import com.yuxi.api.agent.dto.ExecuteToolRequest;
import com.yuxi.api.agent.dto.ExecuteToolResponse;
import com.yuxi.api.agent.dto.GetAgentInfoRequest;
import com.yuxi.api.agent.dto.GetAgentInfoResponse;
import com.yuxi.api.agent.dto.ListAgentsRequest;
import com.yuxi.api.agent.dto.ListAgentsResponse;
import com.yuxi.api.agent.dto.ListProvidersRequest;
import com.yuxi.api.agent.dto.ListProvidersResponse;
import com.yuxi.api.agent.dto.ListToolsRequest;
import com.yuxi.api.agent.dto.ListToolsResponse;
import com.yuxi.api.agent.dto.StreamCompleteRequest;
import com.yuxi.api.agent.dto.StreamCompleteResponse;
import com.yuxi.api.agent.dto.StreamCompleteWithRAGRequest;

/**
 * Agent Service Interface for Dubbo
 */
public interface AgentService {
    
    /**
     * Complete a chat request (non-streaming)
     */
    CompleteResponse complete(CompleteRequest request);
    
    /**
     * Complete with RAG context
     */
    CompleteResponse completeWithRAG(CompleteWithRAGRequest request);
    
    /**
     * Stream complete (async)
     */
    CompletableFuture<StreamCompleteResponse> streamComplete(StreamCompleteRequest request);
    
    /**
     * Stream complete with RAG (async)
     */
    CompletableFuture<StreamCompleteResponse> streamCompleteWithRAG(StreamCompleteWithRAGRequest request);
    
    /**
     * Execute agent (streaming with polling)
     */
    ExecuteAgentResponse executeAgent(ExecuteAgentRequest request);
    
    /**
     * Execute agent (non-streaming, synchronous)
     */
    ExecuteAgentSyncResponse executeAgentSync(ExecuteAgentSyncRequest request);
    
    /**
     * List all available agents
     */
    ListAgentsResponse listAgents(ListAgentsRequest request);
    
    /**
     * Get agent information
     */
    GetAgentInfoResponse getAgentInfo(GetAgentInfoRequest request);
    
    /**
     * List available tools
     */
    ListToolsResponse listTools(ListToolsRequest request);
    
    /**
     * Execute tool directly
     */
    ExecuteToolResponse executeTool(ExecuteToolRequest request);
    
    /**
     * Check provider availability
     */
    CheckProviderResponse checkProvider(CheckProviderRequest request);
    
    /**
     * List available providers
     */
    ListProvidersResponse listProviders(ListProvidersRequest request);
}
