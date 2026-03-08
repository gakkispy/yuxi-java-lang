package com.yuxi.agentservice.registry;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.yuxi.agentservice.agent.IAgent;
import com.yuxi.api.agent.dto.AgentInfo;

class AgentRegistryIT {

    @Test
    void shouldDiscoverThreeCoreAgents() {
        IAgent chatbotAgent = mock(IAgent.class);
        IAgent deepAgent = mock(IAgent.class);
        IAgent reporterAgent = mock(IAgent.class);

        when(chatbotAgent.getInfo()).thenReturn(AgentInfo.builder().id("chatbot").name("Chatbot Agent").build());
        when(deepAgent.getInfo()).thenReturn(AgentInfo.builder().id("deep_agent").name("Deep Agent").build());
        when(reporterAgent.getInfo()).thenReturn(AgentInfo.builder().id("reporter").name("Reporter Agent").build());

        AgentRegistry registry = new AgentRegistry(List.of(chatbotAgent, deepAgent, reporterAgent));
        registry.init();

        List<String> ids = registry.listAgentInfos().stream().map(AgentInfo::getId).toList();
        assertTrue(ids.contains("chatbot"));
        assertTrue(ids.contains("deep_agent"));
        assertTrue(ids.contains("reporter"));
    }
}
