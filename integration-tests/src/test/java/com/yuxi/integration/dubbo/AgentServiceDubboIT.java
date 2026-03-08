package com.yuxi.integration.dubbo;

import static org.assertj.core.api.Assertions.assertThat;

import com.yuxi.api.agent.AgentService;
import com.yuxi.api.agent.dto.AgentInfo;
import com.yuxi.api.agent.dto.CheckProviderRequest;
import com.yuxi.api.agent.dto.CheckProviderResponse;
import com.yuxi.api.agent.dto.CompleteRequest;
import com.yuxi.api.agent.dto.CompleteResponse;
import com.yuxi.api.agent.dto.GetAgentInfoRequest;
import com.yuxi.api.agent.dto.GetAgentInfoResponse;
import com.yuxi.api.agent.dto.LLMMessage;
import com.yuxi.api.agent.dto.ListAgentsRequest;
import com.yuxi.api.agent.dto.ListAgentsResponse;
import com.yuxi.api.agent.dto.ListProvidersRequest;
import com.yuxi.api.agent.dto.ListProvidersResponse;
import com.yuxi.api.agent.dto.ListToolsRequest;
import com.yuxi.api.agent.dto.ListToolsResponse;
import com.yuxi.api.agent.dto.ToolInfo;
import java.util.ArrayList;
import java.util.List;
import org.apache.dubbo.config.annotation.DubboReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Example Dubbo-based integration tests for Agent Service
 * These tests directly invoke Dubbo services without HTTP layer
 */
@DisplayName("Agent Service Dubbo Integration Tests")
class AgentServiceDubboIT extends BaseDubboTest {
    
    @DubboReference(version = "1.0.0", group = "yuxi-know", timeout = DEFAULT_TIMEOUT, check = false)
    private AgentService agentService;
    
    @Test
    @DisplayName("Should complete LLM request via Dubbo")
    void testCompleteLLM() {
        // Prepare messages
        LLMMessage userMsg = LLMMessage.builder()
            .role("user")
            .content("Hello, this is a test message")
            .build();
        
        List<LLMMessage> messages = new ArrayList<>();
        messages.add(userMsg);
        
        CompleteRequest request = CompleteRequest.builder()
            .provider("openai")
            .messages(messages)
            .temperature(0.7)
            .build();
        
        // Call service directly via Dubbo
        CompleteResponse response = agentService.complete(request);
        
        // Verify response
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isNotNull();
        assertThat(response.getStatus().getCode()).isEqualTo(200);
        assertThat(response.getContent()).isNotEmpty();
        assertThat(response.getTotalTokens()).isGreaterThan(0);
    }
    
    @Test
    @DisplayName("Should list all available agents via Dubbo")
    void testListAgents() {
        ListAgentsRequest request = ListAgentsRequest.builder().build();
        
        ListAgentsResponse response = agentService.listAgents(request);
        
        assertThat(response).isNotNull();
        assertThat(response.getStatus().getCode()).isEqualTo(200);
        assertThat(response.getAgents()).isNotNull();
        
        // Verify agent info structure
        if (!response.getAgents().isEmpty()) {
            AgentInfo firstAgent = response.getAgents().get(0);
            assertThat(firstAgent.getId()).isNotEmpty();
            assertThat(firstAgent.getName()).isNotEmpty();
            assertThat(firstAgent.getImplementationLanguage()).isNotEmpty();
        }
    }
    
    @Test
    @DisplayName("Should get specific agent info via Dubbo")
    void testGetAgentInfo() {
        // First list agents to get a valid ID
        ListAgentsRequest listRequest = ListAgentsRequest.builder().build();
        ListAgentsResponse listResponse = agentService.listAgents(listRequest);
        
        if (listResponse.getAgents().isEmpty()) {
            return; // Skip if no agents available
        }
        
        String agentId = listResponse.getAgents().get(0).getId();
        
        // Get specific agent info
        GetAgentInfoRequest request = GetAgentInfoRequest.builder()
            .agentId(agentId)
            .build();
        
        GetAgentInfoResponse response = agentService.getAgentInfo(request);
        
        assertThat(response).isNotNull();
        assertThat(response.getStatus().getCode()).isEqualTo(200);
        assertThat(response.getAgent()).isNotNull();
        assertThat(response.getAgent().getId()).isEqualTo(agentId);
    }
    
    @Test
    @DisplayName("Should list available LLM providers via Dubbo")
    void testListProviders() {
        ListProvidersRequest request = ListProvidersRequest.builder().build();
        
        ListProvidersResponse response = agentService.listProviders(request);
        
        assertThat(response).isNotNull();
        assertThat(response.getStatus().getCode()).isEqualTo(200);
        assertThat(response.getProviders()).isNotNull();
        assertThat(response.getProviders()).contains("openai");
    }
    
    @Test
    @DisplayName("Should check provider availability via Dubbo")
    void testCheckProvider() {
        CheckProviderRequest request = CheckProviderRequest.builder()
            .provider("openai")
            .build();
        
        CheckProviderResponse response = agentService.checkProvider(request);
        
        assertThat(response).isNotNull();
        assertThat(response.getStatus().getCode()).isEqualTo(200);
        assertThat(response.getAvailable()).isNotNull();
    }
    
    @Test
    @DisplayName("Should list available tools via Dubbo")
    void testListTools() {
        ListToolsRequest request = ListToolsRequest.builder().build();
        
        ListToolsResponse response = agentService.listTools(request);
        
        assertThat(response).isNotNull();
        assertThat(response.getStatus().getCode()).isEqualTo(200);
        assertThat(response.getTools()).isNotNull();
        
        // Verify tool info structure
        if (!response.getTools().isEmpty()) {
            ToolInfo firstTool = response.getTools().get(0);
            assertThat(firstTool.getName()).isNotEmpty();
            assertThat(firstTool.getDescription()).isNotEmpty();
        }
    }
}
